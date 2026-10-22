package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.service.OdooService;
import com.vayurathaEcom.vayuecom.service.OdooSyncService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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

    private final ProductRepository productRepository;
    private final OdooService odooService;
    private final OdooStockSyncService odooStockSyncService;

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
        pushNewProductsToOdoo(odooProducts);

        // Phase 2: Odoo -> Dashboard (name, price, stock, archive)
        odooStockSyncService.syncFromOdoo(odooProducts);

        log.info("========== ODOO SYNC CYCLE COMPLETED ==========");
    }

    private void pushNewProductsToOdoo(List<Map<String, Object>> odooProducts) {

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
                    if (!odooIds.contains(existingLink)) {
                        log.warn(
                                "Dashboard product '{}' (ID {}) is linked to Odoo ID {}, " +
                                        "but that product no longer exists in Odoo.",
                                productName, product.getId(), existingLink
                        );
                    }
                    skipped++;
                    continue;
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

        log.info("Dashboard -> Odoo: created={}, linked={}, skipped={}, failed={}",
                created, linked, skipped, failed);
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