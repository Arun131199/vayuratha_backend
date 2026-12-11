package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.enums.ProductCategory;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.service.OdooService;
import com.vayurathaEcom.vayuecom.service.OdooSyncService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class OdooSyncServiceImpl implements OdooSyncService {

    private static final String DEFAULT_DESCRIPTION =
            "Imported from Odoo. Please update the description.";

    private final ProductRepository productRepository;
    private final OdooService odooService;
    private final OdooStockSyncService odooStockSyncService;

    @Value("${odoo.sync.import-enabled:true}")
    private boolean importEnabled;

    @Value("${odoo.sync.import-active:false}")
    private boolean importActive;

    @Value("${odoo.sync.default-brand:Vayuratha}")
    private String defaultBrand;

    /**
     * One-time repair switch. When true, active dashboard products that are linked to an
     * Odoo ID which does not exist in the connected Odoo database are unlinked and then
     * created again in Odoo. Turn it on once, wait for one sync cycle, then turn it off.
     */
    @Value("${odoo.sync.relink-missing:false}")
    private boolean relinkMissing;

    @Override
    public void syncPendingRecords() {

        log.info("========== ODOO SYNC CYCLE STARTED ==========");

        Integer uid = odooService.authenticate();
        if (uid == null || uid <= 0) {
            throw new IllegalStateException(
                    "Odoo authentication failed. Check Odoo URL, database, username and API key."
            );
        }

        List<Map<String, Object>> odooProducts = odooService.getProducts();
        if (odooProducts == null) {
            throw new IllegalStateException("Odoo returned a null product list. Sync stopped.");
        }
        log.info("Products fetched from Odoo: {}", odooProducts.size());

        // Phase 1: Dashboard -> Odoo (create or link products that are not linked yet)
        int pushed = pushNewProductsToOdoo(odooProducts);

        // Products were created or linked in Odoo just now, so the list above is outdated.
        // Fetch it again, otherwise Phase 2 would treat the new products as deleted in Odoo.
        if (pushed > 0) {
            List<Map<String, Object>> refreshed = odooService.getProducts();
            if (refreshed != null) {
                odooProducts = refreshed;
                log.info("Products fetched from Odoo after push: {}", odooProducts.size());
            }
        }

        // Phase 2: Odoo -> Dashboard (name, price, stock, archive)
        odooStockSyncService.syncFromOdoo(odooProducts);

        // Phase 3: Odoo -> Dashboard (import products that exist only in Odoo)
        importNewProductsFromOdoo(odooProducts);

        log.info("========== ODOO SYNC CYCLE COMPLETED ==========");
    }

    /**
     * @return number of dashboard products that were created or linked in Odoo
     */
    private int pushNewProductsToOdoo(List<Map<String, Object>> odooProducts) {

        Set<Integer> odooIds = new HashSet<>();
        Map<String, Integer> odooIdBySku = new HashMap<>();
        Map<String, List<Integer>> odooIdsByName = new HashMap<>();

        for (Map<String, Object> odooProduct : odooProducts) {
            if (!(odooProduct.get("id") instanceof Number idNumber)) {
                continue;
            }
            Integer odooId = idNumber.intValue();
            odooIds.add(odooId);

            // Archived Odoo products are not used for matching
            if (Boolean.FALSE.equals(odooProduct.get("active"))) {
                continue;
            }

            // Odoo returns Boolean false when default_code is empty
            if (odooProduct.get("default_code") instanceof String sku && !sku.isBlank()) {
                odooIdBySku.put(normalize(sku), odooId);
            }
            if (odooProduct.get("name") != null) {
                String name = normalize(odooProduct.get("name").toString());
                if (!name.isBlank()) {
                    odooIdsByName.computeIfAbsent(name, key -> new ArrayList<>()).add(odooId);
                }
            }
        }

        List<ProductEntity> dashboardProducts = productRepository.findAll();
        Set<Integer> linkedOdooIds = dashboardProducts.stream()
                .map(ProductEntity::getOdooProductId)
                .filter(id -> id != null)
                .collect(Collectors.toCollection(HashSet::new));

        int created = 0;
        int linked = 0;
        int relinked = 0;
        int skipped = 0;
        int failed = 0;

        for (ProductEntity product : dashboardProducts) {
            try {
                if (product == null || !product.isActive()) {
                    skipped++;
                    continue;
                }

                String productName = product.getProductName();
                if (productName == null || productName.isBlank()) {
                    skipped++;
                    log.warn("SKIPPED: Product name is missing. Dashboard ID: {}", product.getId());
                    continue;
                }

                // Already linked
                Integer existingLink = product.getOdooProductId();
                if (existingLink != null) {
                    if (odooIds.contains(existingLink)) {
                        skipped++;
                        continue;
                    }

                    // Linked to an Odoo ID that does not exist in this Odoo database
                    if (!relinkMissing) {
                        log.warn(
                                "Dashboard product '{}' (ID {}) is linked to Odoo ID {}, " +
                                        "but that product does not exist in Odoo. " +
                                        "Set odoo.sync.relink-missing=true once to create it in Odoo again.",
                                productName, product.getId(), existingLink
                        );
                        skipped++;
                        continue;
                    }

                    log.warn("RELINK: Dashboard ID {} ('{}') was linked to missing Odoo ID {}. Unlinking.",
                            product.getId(), productName, existingLink);
                    productRepository.updateOdooProductId(product.getId(), null);
                    linkedOdooIds.remove(existingLink);
                    product.setOdooProductId(null);
                    relinked++;
                    // continue below: match with an existing Odoo product, or create a new one
                }

                // Try to link with an existing Odoo product (SKU first, then unique name)
                Integer matchId = findMatch(product, odooIdBySku, odooIdsByName);
                if (matchId != null) {
                    if (linkedOdooIds.contains(matchId)) {
                        skipped++;
                        log.warn(
                                "SKIPPED: Odoo ID {} is already linked to another dashboard product. " +
                                        "Dashboard ID: {}, Name: {}",
                                matchId, product.getId(), productName
                        );
                        continue;
                    }

                    productRepository.updateOdooProductId(product.getId(), matchId);
                    linkedOdooIds.add(matchId);
                    linked++;
                    log.info("LINKED: Dashboard ID {} ('{}') -> Odoo ID {}",
                            product.getId(), productName, matchId);
                    continue;
                }

                // Not in Odoo: create it
                BigDecimal price = product.getPrice();
                if (price == null || price.signum() < 0) {
                    skipped++;
                    log.warn("SKIPPED: Invalid price. Dashboard ID: {}, Product: {}, Price: {}",
                            product.getId(), productName, price);
                    continue;
                }

                Integer newOdooId = odooService.createProduct(
                        productName.trim(),
                        price.doubleValue(),
                        product.getProductId()
                );

                if (newOdooId == null || newOdooId <= 0) {
                    throw new IllegalStateException("Odoo did not return a valid product ID.");
                }

                productRepository.updateOdooProductId(product.getId(), newOdooId);
                if (product.getStock() != null && product.getStock() > 0) {
                    try {
                        odooService.updateProductStock(newOdooId, product.getStock().doubleValue());
                    } catch (Exception stockError) {
                        log.error(
                                "Product created in Odoo but the initial stock push failed. " +
                                        "Dashboard ID: {}, Odoo ID: {}. Set the stock in Odoo manually, " +
                                        "otherwise the next sync resets dashboard stock to 0. Error: {}",
                                product.getId(), newOdooId, stockError.getMessage(), stockError
                        );
                    }
                }

                linkedOdooIds.add(newOdooId);
                odooIds.add(newOdooId);
                odooIdsByName
                        .computeIfAbsent(normalize(productName), key -> new ArrayList<>())
                        .add(newOdooId);
                if (product.getProductId() != null && !product.getProductId().isBlank()) {
                    odooIdBySku.put(normalize(product.getProductId()), newOdooId);
                }

                created++;
                log.info("CREATED: Dashboard ID {} ('{}') -> Odoo ID {}",
                        product.getId(), productName, newOdooId);

            } catch (Exception e) {
                failed++;
                log.error(
                        "FAILED: Could not push dashboard product. Dashboard ID: {}, Product: {}, Error: {}",
                        product == null ? null : product.getId(),
                        product == null ? null : product.getProductName(),
                        e.getMessage(),
                        e
                );
            }
        }

        log.info("Dashboard -> Odoo: created={}, linked={}, relinked={}, skipped={}, failed={}",
                created, linked, relinked, skipped, failed);

        return created + linked;
    }

    /**
     * Phase 3: Odoo products that are not linked to any dashboard product are
     * imported into the dashboard. They are saved as inactive by default, so the
     * admin can complete the details (images, description, category, brand) in the
     * Archived list and then restore them. Set odoo.sync.import-active=true to make
     * them live immediately.
     */
    private void importNewProductsFromOdoo(List<Map<String, Object>> odooProducts) {

        if (!importEnabled) {
            log.info("Odoo -> Dashboard import skipped (odoo.sync.import-enabled=false)");
            return;
        }

        // Read fresh from the database: Phase 1 may have linked or created products just now
        List<ProductEntity> dashboardProducts = productRepository.findAll();

        Set<Integer> linkedOdooIds = dashboardProducts.stream()
                .map(ProductEntity::getOdooProductId)
                .filter(id -> id != null)
                .collect(Collectors.toCollection(HashSet::new));

        Set<String> existingSkus = dashboardProducts.stream()
                .map(p -> normalize(p.getProductId()))
                .collect(Collectors.toCollection(HashSet::new));

        Set<String> existingNames = dashboardProducts.stream()
                .map(p -> normalize(p.getProductName()))
                .collect(Collectors.toCollection(HashSet::new));

        int imported = 0;
        int skipped = 0;
        int failed = 0;

        for (Map<String, Object> odooProduct : odooProducts) {

            Integer odooId = null;
            try {
                if (!(odooProduct.get("id") instanceof Number idNumber)) {
                    continue;
                }
                odooId = idNumber.intValue();

                // Archived Odoo products are never imported
                if (Boolean.FALSE.equals(odooProduct.get("active"))) {
                    continue;
                }

                // Already linked to a dashboard product
                if (linkedOdooIds.contains(odooId)) {
                    continue;
                }

                String name = odooProduct.get("name") instanceof String s ? s.trim() : "";
                if (name.isBlank()) {
                    skipped++;
                    log.warn("IMPORT SKIPPED: Odoo ID {} has no name.", odooId);
                    continue;
                }

                // A dashboard product with the same name already exists but is not linked
                // (for example, several Odoo products have the same name). Do not duplicate it.
                if (existingNames.contains(normalize(name))) {
                    skipped++;
                    log.warn("IMPORT SKIPPED: Dashboard already has a product named '{}'. Odoo ID: {}",
                            name, odooId);
                    continue;
                }

                String sku = odooProduct.get("default_code") instanceof String code && !code.isBlank()
                        ? code.trim()
                        : "ODOO-" + odooId;

                if (existingSkus.contains(normalize(sku))) {
                    skipped++;
                    log.warn("IMPORT SKIPPED: Product ID (SKU) '{}' already exists. Odoo ID: {}",
                            sku, odooId);
                    continue;
                }

                BigDecimal price = BigDecimal.ZERO;
                if (odooProduct.get("list_price") instanceof Number priceNumber
                        && priceNumber.doubleValue() > 0) {
                    price = BigDecimal.valueOf(priceNumber.doubleValue())
                            .setScale(2, RoundingMode.HALF_UP);
                }

                int stock = 0;
                if (odooProduct.get("qty_available") instanceof Number quantityNumber) {
                    stock = Math.max(0, (int) Math.round(quantityNumber.doubleValue()));
                }

                String description = odooProduct.get("description_sale") instanceof String desc
                        && !desc.isBlank()
                        ? desc.trim()
                        : DEFAULT_DESCRIPTION;

                ProductCategory category = mapCategory(readCategoryName(odooProduct.get("categ_id")));

                ProductEntity entity = ProductEntity.builder()
                        .productId(sku)
                        .productName(name)
                        .description(description)
                        .price(price)
                        .stock(stock)
                        .category(category)
                        .brand(defaultBrand)
                        .odooProductId(odooId)
                        .isActive(importActive)
                        .build();

                productRepository.save(entity);

                linkedOdooIds.add(odooId);
                existingSkus.add(normalize(sku));
                existingNames.add(normalize(name));
                imported++;

                log.info("IMPORTED: Odoo ID {} ('{}') -> Dashboard ID {} (active={}, category={})",
                        odooId, name, entity.getId(), importActive, category);

            } catch (Exception e) {
                failed++;
                log.error("IMPORT FAILED: Odoo ID {}, Error: {}", odooId, e.getMessage(), e);
            }
        }

        log.info("Odoo -> Dashboard import: imported={}, skipped={}, failed={}",
                imported, skipped, failed);
    }

    private String readCategoryName(Object categ) {
        if (categ instanceof Object[] array && array.length > 1 && array[1] != null) {
            return array[1].toString();
        }
        if (categ instanceof List<?> list && list.size() > 1 && list.get(1) != null) {
            return list.get(1).toString();
        }
        return "";
    }

    private ProductCategory mapCategory(String odooCategoryName) {
        String value = normalize(odooCategoryName);
        if (value.contains("spare")) {
            return ProductCategory.SPARE_PARTS;
        }
        if (value.contains("accessor")) {
            return ProductCategory.ACCESSORIES;
        }
        if (value.contains("batter")) {
            return ProductCategory.BATTERIES;
        }
        if (value.contains("camera")) {
            return ProductCategory.CAMERAS;
        }
        if (value.contains("controller")) {
            return ProductCategory.CONTROLLERS;
        }
        if (value.contains("drone")) {
            return ProductCategory.DRONE;
        }
        if(value.contains("esc")) {
            return ProductCategory.ESC;
        }
        if(value.contains("gps")){
            return ProductCategory.GPS;
        }
        if(value.contains("motor")) {
            return ProductCategory.MOTOR;
        }
        if(value.contains("flight_control_board")) {
            return ProductCategory.FLIGHT_CONTROL_BOARD;
        }
        if (value.contains("frames")) {
            return ProductCategory.FRAMES;
        }


        return ProductCategory.OTHER;
    }

    private Integer findMatch(ProductEntity product,
                              Map<String, Integer> odooIdBySku,
                              Map<String, List<Integer>> odooIdsByName) {

        String sku = normalize(product.getProductId());
        if (!sku.isBlank() && odooIdBySku.containsKey(sku)) {
            return odooIdBySku.get(sku);
        }

        List<Integer> sameName = odooIdsByName.get(normalize(product.getProductName()));
        if (sameName != null && sameName.size() == 1) {
            return sameName.get(0);
        }
        return null;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}