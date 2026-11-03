package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.config.OdooConfig;
import com.vayurathaEcom.vayuecom.service.OdooService;

import lombok.extern.slf4j.Slf4j;

import org.apache.xmlrpc.XmlRpcException;
import org.apache.xmlrpc.client.XmlRpcClient;
import org.apache.xmlrpc.client.XmlRpcClientConfigImpl;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class OdooServiceImpl implements OdooService {
    private static final String COMMON_ENDPOINT = "/xmlrpc/2/common";
    private static final String OBJECT_ENDPOINT = "/xmlrpc/2/object";
    private static final int PAGE_SIZE = 200;
    private static final Object[] PRODUCT_FIELDS = {
            "id", "name", "list_price", "default_code", "active", "qty_available",
            "description_sale", "categ_id"
    };

    @Value("${odoo.stock.location-id}")
    private Integer stockLocationId;

    private final OdooConfig odooConfig;
    private volatile Integer cachedUid;

    public OdooServiceImpl(OdooConfig odooConfig) {
        this.odooConfig = odooConfig;
    }

    private XmlRpcClient createClient(String endpoint) throws Exception {
        String baseUrl = odooConfig.getUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("Odoo URL is not configured");
        }

        String endpointUrl = baseUrl.trim().replaceAll("/+$", "") + endpoint;
        log.debug("Odoo XML-RPC endpoint: {}", endpointUrl);

        XmlRpcClientConfigImpl config = new XmlRpcClientConfigImpl();
        config.setServerURL(new URL(endpointUrl));
        config.setEnabledForExtensions(true);
        config.setConnectionTimeout(10_000);
        config.setReplyTimeout(30_000);

        XmlRpcClient client = new XmlRpcClient();
        client.setConfig(config);
        return client;
    }

    private Integer getAuthenticatedUid() throws Exception {
        Integer uid = cachedUid;
        if (uid != null) {
            return uid;
        }

        synchronized (this) {
            if (cachedUid != null) {
                return cachedUid;
            }

            XmlRpcClient client = createClient(COMMON_ENDPOINT);
            Object result = client.execute(
                    "authenticate",
                    new Object[]{
                            odooConfig.getDatabase(),
                            odooConfig.getUsername(),
                            odooConfig.getApiKey(),
                            new HashMap<String, Object>()
                    }
            );

            if (!(result instanceof Number)) {
                throw new IllegalStateException(
                        "Odoo authentication failed. Check URL, database, username and API key."
                );
            }

            int value = ((Number) result).intValue();
            if (value <= 0) {
                throw new IllegalStateException("Odoo returned an invalid user ID");
            }

            cachedUid = value;
            return cachedUid;
        }
    }

    private Object executeKw(String model,
                             String method,
                             Object[] args,
                             Map<String, Object> kwargs) throws Exception {
        Integer uid = getAuthenticatedUid();
        XmlRpcClient client = createClient(OBJECT_ENDPOINT);

        try {
            return client.execute(
                    "execute_kw",
                    new Object[]{
                            odooConfig.getDatabase(),
                            uid,
                            odooConfig.getApiKey(),
                            model,
                            method,
                            args,
                            kwargs == null ? new HashMap<String, Object>() : kwargs
                    }
            );
        } catch (XmlRpcException e) {
            // API key may have been revoked or changed, so authenticate again next time
            cachedUid = null;
            throw e;
        }
    }

    private Integer requireStockLocation() {
        if (stockLocationId == null || stockLocationId <= 0) {
            throw new IllegalStateException(
                    "Configure odoo.stock.location-id before using Odoo stock features"
            );
        }
        return stockLocationId;
    }

    private Object firstElement(Object result) {
        if (result instanceof Object[] array && array.length > 0) {
            return array[0];
        }
        if (result instanceof List<?> list && !list.isEmpty()) {
            return list.get(0);
        }
        return null;
    }

    private Integer extractId(Object result, String operation) {
        if (result instanceof Number direct) {
            return direct.intValue();
        }
        Object first = firstElement(result);
        if (first instanceof Number inner) {
            return inner.intValue();
        }
        throw new IllegalStateException(
                "Unexpected Odoo response while trying to " + operation + ": "
                        + (result instanceof Object[] array
                        ? Arrays.deepToString(array)
                        : String.valueOf(result))
        );
    }

    private List<Map<String, Object>> convertRows(Object result, String operation) {
        List<Map<String, Object>> rows = new ArrayList<>();

        if (result instanceof Object[] array) {
            for (Object row : array) {
                rows.add(convertRow(row, operation));
            }
        } else if (result instanceof List<?> list) {
            for (Object row : list) {
                rows.add(convertRow(row, operation));
            }
        } else {
            throw new IllegalStateException(
                    "Unexpected Odoo response while trying to " + operation + ": "
                            + (result == null ? "null" : result.getClass().getName())
            );
        }
        return rows;
    }

    private Map<String, Object> convertRow(Object row, String operation) {
        if (!(row instanceof Map<?, ?> map)) {
            throw new IllegalStateException(
                    "Unexpected Odoo row while trying to " + operation
            );
        }
        Map<String, Object> converted = new HashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() != null) {
                converted.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return converted;
    }

    @Override
    public Integer authenticate() {
        try {
            return getAuthenticatedUid();
        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to authenticate with Odoo: " + e.getMessage(), e
            );
        }
    }

    @Override
    public List<Map<String, Object>> getProducts() {
        try {
            List<Map<String, Object>> all = new ArrayList<>();
            int offset = 0;

            while (true) {
                Map<String, Object> context = new HashMap<>();
                context.put("active_test", false);

                Map<String, Object> kwargs = new HashMap<>();
                kwargs.put("fields", PRODUCT_FIELDS);
                kwargs.put("limit", PAGE_SIZE);
                kwargs.put("offset", offset);
                kwargs.put("order", "id asc");
                kwargs.put("context", context);

                Object result = executeKw(
                        "product.product",
                        "search_read",
                        new Object[]{new Object[]{}},
                        kwargs
                );

                List<Map<String, Object>> page = convertRows(result, "fetch products");
                all.addAll(page);

                if (page.size() < PAGE_SIZE) {
                    break;
                }
                offset += PAGE_SIZE;
            }
            return all;
        } catch (Exception e) {
            log.error("Failed to fetch Odoo products: {}", e.getMessage());
            throw new RuntimeException("Failed to fetch Odoo products: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> getProduct(Integer productId) {
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("A valid Odoo product ID is required");
        }

        try {
            Map<String, Object> kwargs = new HashMap<>();
            kwargs.put("fields", PRODUCT_FIELDS);

            Object result = executeKw(
                    "product.product",
                    "read",
                    new Object[]{new Object[]{productId}},
                    kwargs
            );

            List<Map<String, Object>> products = convertRows(result, "fetch product");
            if (products.isEmpty()) {
                throw new IllegalArgumentException("Odoo product not found: " + productId);
            }
            return products.get(0);
        } catch (Exception e) {
            throw new RuntimeException("Failed to fetch Odoo product: " + e.getMessage(), e);
        }
    }

    @Override
    public Integer createProduct(String name, Double price) {
        return createProduct(name, price, null);
    }

    @Override
    public Integer createProduct(String name, Double price, String sku) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name is required");
        }
        if (price == null || !Double.isFinite(price) || price < 0) {
            throw new IllegalArgumentException("A valid product price is required");
        }

        try {
            Map<String, Object> productData = new HashMap<>();
            productData.put("name", name.trim());
            productData.put("list_price", price);
            productData.put("type", "consu");
            productData.put("is_storable", true); // Odoo 18+ "Track Inventory"
            if (sku != null && !sku.isBlank()) {
                productData.put("default_code", sku.trim());
            }

            Object created = executeKw(
                    "product.template",
                    "create",
                    new Object[]{new Object[]{productData}},
                    new HashMap<>()
            );
            Integer templateId = extractId(created, "create product template");

            Object[] domain = {
                    new Object[]{"product_tmpl_id", "=", templateId}
            };
            Map<String, Object> searchKwargs = new HashMap<>();
            searchKwargs.put("limit", 1);

            Object variants = executeKw(
                    "product.product",
                    "search",
                    new Object[]{domain},
                    searchKwargs
            );

            Object firstVariant = firstElement(variants);
            if (!(firstVariant instanceof Number)) {
                throw new IllegalStateException(
                        "Product template " + templateId + " has no product.product variant"
                );
            }
            return ((Number) firstVariant).intValue();

        } catch (Exception e) {
            log.error("Failed to create Odoo product '{}': {}", name, e.getMessage());
            throw new RuntimeException("Failed to create Odoo product: " + e.getMessage(), e);
        }
    }

    @Override
    public Integer updateProductStock(Integer odooProductId, Double quantity) {
        if (odooProductId == null || odooProductId <= 0) {
            throw new IllegalArgumentException("Invalid Odoo product ID");
        }
        if (quantity == null || quantity < 0) {
            throw new IllegalArgumentException("Stock quantity cannot be negative");
        }
        Integer locationId = requireStockLocation();

        try {
            Map<String, Object> inventoryContext = new HashMap<>();
            inventoryContext.put("inventory_mode", true);
            Map<String, Object> inventoryKwargs = new HashMap<>();
            inventoryKwargs.put("context", inventoryContext);

            Object[] domain = {
                    new Object[]{"product_id", "=", odooProductId},
                    new Object[]{"location_id", "=", locationId}
            };
            Map<String, Object> searchKwargs = new HashMap<>();
            searchKwargs.put("limit", 1);

            Object found = executeKw(
                    "stock.quant",
                    "search",
                    new Object[]{domain},
                    searchKwargs
            );

            Integer quantId;
            Object first = firstElement(found);

            if (first instanceof Number existing) {
                quantId = existing.intValue();

                Map<String, Object> values = new HashMap<>();
                values.put("inventory_quantity", quantity);

                executeKw(
                        "stock.quant",
                        "write",
                        new Object[]{new Object[]{quantId}, values},
                        inventoryKwargs
                );
            } else {
                Map<String, Object> values = new HashMap<>();
                values.put("product_id", odooProductId);
                values.put("location_id", locationId);
                values.put("inventory_quantity", quantity);

                Object created = executeKw(
                        "stock.quant",
                        "create",
                        new Object[]{new Object[]{values}},
                        inventoryKwargs
                );
                quantId = extractId(created, "create stock quant");
            }

            executeKw(
                    "stock.quant",
                    "action_apply_inventory",
                    new Object[]{new Object[]{quantId}},
                    inventoryKwargs
            );

            return quantId;
        } catch (Exception e) {
            log.error("Failed to update Odoo stock for product ID {}", odooProductId, e);
            throw new IllegalStateException("Odoo stock adjustment failed: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Map<String, Object>> getStockQuants(Integer odooProductId) {
        if (odooProductId == null || odooProductId <= 0) {
            throw new IllegalArgumentException("Invalid Odoo product ID");
        }
        Integer locationId = requireStockLocation();

        try {
            Object[] domain = {
                    new Object[]{"product_id", "=", odooProductId},
                    new Object[]{"location_id", "=", locationId}
            };

            Map<String, Object> kwargs = new HashMap<>();
            kwargs.put("fields", new Object[]{
                    "id", "product_id", "location_id",
                    "quantity", "reserved_quantity", "inventory_quantity"
            });
            kwargs.put("limit", 100);

            Object result = executeKw(
                    "stock.quant",
                    "search_read",
                    new Object[]{domain},
                    kwargs
            );
            return convertRows(result, "fetch stock quants");
        } catch (Exception e) {
            log.error("Failed to read Odoo stock.quant records", e);
            throw new IllegalStateException("Failed to retrieve Odoo stock quants", e);
        }
    }

    @Override
    public List<Map<String, Object>> getInternalLocations() {
        try {
            Object[] domain = {
                    new Object[]{"usage", "=", "internal"},
                    new Object[]{"active", "=", true}
            };

            Map<String, Object> kwargs = new HashMap<>();
            kwargs.put("fields", new Object[]{
                    "id", "name", "complete_name", "location_id", "active"
            });
            kwargs.put("limit", 100);

            Object result = executeKw(
                    "stock.location",
                    "search_read",
                    new Object[]{domain},
                    kwargs
            );
            return convertRows(result, "fetch internal locations");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to retrieve Odoo internal locations", e);
        }
    }

    @Override
    public String deleteProduct(Integer odooProductId) {
        if (odooProductId == null || odooProductId <= 0) {
            throw new IllegalArgumentException("Invalid Odoo product ID");
        }

        try {
            executeKw(
                    "product.product",
                    "unlink",
                    new Object[]{new Object[]{odooProductId}},
                    new HashMap<>()
            );
            log.info("Odoo product {} deleted", odooProductId);
            return "DELETED";

        } catch (Exception deleteError) {
            log.warn(
                    "Odoo refused to delete product {} ({}). Archiving it instead.",
                    odooProductId, deleteError.getMessage()
            );

            try {
                Map<String, Object> values = new HashMap<>();
                values.put("active", false);

                executeKw(
                        "product.product",
                        "write",
                        new Object[]{new Object[]{odooProductId}, values},
                        new HashMap<>()
                );
                log.info("Odoo product {} archived", odooProductId);
                return "ARCHIVED";

            } catch (Exception archiveError) {
                throw new IllegalStateException(
                        "Could not delete or archive Odoo product " + odooProductId
                                + ": " + archiveError.getMessage(), archiveError
                );
            }
        }
    }

    @Override
    public void setProductActive(Integer odooProductId, boolean active) {
        if (odooProductId == null || odooProductId <= 0) {
            throw new IllegalArgumentException("Invalid Odoo product ID");
        }

        try {
            Map<String, Object> values = new HashMap<>();
            values.put("active", active);

            executeKw(
                    "product.product",
                    "write",
                    new Object[]{new Object[]{odooProductId}, values},
                    new HashMap<>()
            );
            log.info("Odoo product {} {}", odooProductId, active ? "unarchived" : "archived");
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not " + (active ? "unarchive" : "archive")
                            + " Odoo product " + odooProductId + ": " + e.getMessage(), e
            );
        }
    }
}