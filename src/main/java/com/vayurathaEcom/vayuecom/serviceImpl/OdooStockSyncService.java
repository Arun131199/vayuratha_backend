package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.service.OdooService;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
public class OdooStockSyncService {

    private final OdooService odooService;
    private final ProductRepository productRepository;

    @Value("${odoo.sync.delete-enabled:true}")
    private boolean deleteEnabled;

    @Value("${odoo.sync.max-deletes-per-cycle:5}")
    private int maxDeletesPerCycle;

    public OdooStockSyncService(
            OdooService odooService,
            ProductRepository productRepository) {
        this.odooService = odooService;
        this.productRepository = productRepository;
    }

    @Transactional
    public Map<String, Object> syncStock() {
        List<Map<String, Object>> odooProducts = odooService.getProducts();
        if (odooProducts == null) {
            throw new IllegalStateException("Could not fetch products from Odoo");
        }
        return syncFromOdoo(odooProducts);
    }

    @Transactional
    public Map<String, Object> syncFromOdoo(List<Map<String, Object>> odooProducts) {

        log.info("========== ODOO -> DASHBOARD SYNC STARTED ==========");
        log.info("Products received from Odoo: {}", odooProducts.size());

        Map<Integer, ProductEntity> linkedProducts = productRepository.findAll().stream()
                .filter(p -> p.getOdooProductId() != null)
                .collect(Collectors.toMap(
                        ProductEntity::getOdooProductId,
                        Function.identity(),
                        (first, second) -> first
                ));

        Set<Integer> odooIds = new HashSet<>();

        int updated = 0;
        int unchanged = 0;
        int notLinked = 0;
        int failed = 0;

        for (Map<String, Object> odooProduct : odooProducts) {

            Object idValue = odooProduct.get("id");
            if (!(idValue instanceof Number idNumber)) {
                notLinked++;
                continue;
            }

            Integer odooId = idNumber.intValue();
            odooIds.add(odooId);

            ProductEntity local = linkedProducts.get(odooId);

            if (local == null) {
                notLinked++;
                log.debug(
                        "Odoo product {} ('{}') is not linked to any dashboard product.",
                        odooId, odooProduct.get("name")
                );
                continue;
            }

            try {
                List<String> changes = new ArrayList<>();

                // ── Name ──
                Object nameValue = odooProduct.get("name");
                if (nameValue instanceof String odooName && !odooName.isBlank()) {
                    String newName = odooName.trim();
                    if (!newName.equals(local.getProductName())) {
                        changes.add("name: '" + local.getProductName() + "' -> '" + newName + "'");
                        local.setProductName(newName);
                    }
                }

                // ── Price ──
                Object priceValue = odooProduct.get("list_price");
                if (priceValue instanceof Number priceNumber) {
                    BigDecimal newPrice = BigDecimal
                            .valueOf(priceNumber.doubleValue())
                            .setScale(2, RoundingMode.HALF_UP);

                    if (local.getPrice() == null || local.getPrice().compareTo(newPrice) != 0) {
                        changes.add("price: " + local.getPrice() + " -> " + newPrice);
                        local.setPrice(newPrice);
                    }
                }

                // ── Stock ──
                Object quantityValue = odooProduct.get("qty_available");
                if (quantityValue instanceof Number quantityNumber) {
                    int newStock = Math.max(0, (int) Math.round(quantityNumber.doubleValue()));

                    if (local.getStock() == null || local.getStock() != newStock) {
                        changes.add("stock: " + local.getStock() + " -> " + newStock);
                        local.setStock(newStock);
                    }
                }

                // ── Archived in Odoo -> inactive on dashboard ──
                if (Boolean.FALSE.equals(odooProduct.get("active")) && local.isActive()) {
                    changes.add("active: true -> false (archived in Odoo)");
                    local.setActive(false);
                }

                if (changes.isEmpty()) {
                    unchanged++;
                    continue;
                }

                productRepository.save(local);
                updated++;
                log.info(
                        "UPDATED: Dashboard ID={}, Odoo ID={}, Changes={}",
                        local.getId(), odooId, changes
                );

            } catch (Exception e) {
                failed++;
                log.error(
                        "FAILED: Odoo -> dashboard sync. Odoo ID={}, Error={}",
                        odooId, e.getMessage(), e
                );
            }
        }

        int deleted = handleProductsDeletedInOdoo(linkedProducts, odooIds, odooProducts.size());

        Map<String, Object> response = new HashMap<>();
        response.put("success", failed == 0);
        response.put("updated", updated);
        response.put("unchanged", unchanged);
        response.put("notLinked", notLinked);
        response.put("deleted", deleted);
        response.put("failed", failed);
        response.put("message", "Odoo to dashboard sync completed");

        log.info("========== ODOO -> DASHBOARD SYNC SUMMARY ==========");
        log.info("Updated    : {}", updated);
        log.info("Unchanged  : {}", unchanged);
        log.info("Not linked : {} (Odoo products without a dashboard product)", notLinked);
        log.info("Deleted    : {} (deleted in Odoo)", deleted);
        log.info("Failed     : {}", failed);
        log.info("====================================================");

        return response;
    }

    private int handleProductsDeletedInOdoo(Map<Integer, ProductEntity> linkedProducts,
                                            Set<Integer> odooIds,
                                            int odooProductCount) {

        List<ProductEntity> missing = linkedProducts.entrySet().stream()
                .filter(entry -> !odooIds.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());

        if (missing.isEmpty()) {
            return 0;
        }

        if (!deleteEnabled) {
            log.info("{} dashboard product(s) are missing in Odoo, but odoo.sync.delete-enabled=false.",
                    missing.size());
            return 0;
        }

        // ── Safety guards: never mass delete because of a wrong database or an empty response ──
        if (odooProductCount == 0) {
            log.error(
                    "DELETE ABORTED: Odoo returned 0 products while {} dashboard products are linked. " +
                            "Check the Odoo URL and database.", linkedProducts.size());
            return 0;
        }

        if (linkedProducts.size() > 1 && missing.size() == linkedProducts.size()) {
            log.error(
                    "DELETE ABORTED: ALL {} linked dashboard products are missing in Odoo. " +
                            "This looks like a wrong Odoo database, not a real delete.",
                    missing.size());
            return 0;
        }

        if (missing.size() > maxDeletesPerCycle) {
            log.error(
                    "DELETE ABORTED: {} products are missing in Odoo, more than the limit of {} per cycle " +
                            "(odoo.sync.max-deletes-per-cycle).", missing.size(), maxDeletesPerCycle);
            return 0;
        }

        int deleted = 0;

        for (ProductEntity local : missing) {
            try {
                Integer oldOdooId = local.getOdooProductId();
                boolean wasActive = local.isActive();

                local.setActive(false);
                local.setOdooProductId(null);
                productRepository.save(local);

                if (wasActive) {
                    deleted++;
                    log.info(
                            "DELETED IN ODOO: Dashboard ID={} ('{}') set to inactive, Odoo ID {} unlinked",
                            local.getId(), local.getProductName(), oldOdooId
                    );
                } else {
                    log.info(
                            "Odoo ID {} no longer exists. Unlinked inactive dashboard product ID={}",
                            oldOdooId, local.getId()
                    );
                }
            } catch (Exception e) {
                log.error(
                        "FAILED: Could not apply Odoo delete to dashboard product ID={}. Error={}",
                        local.getId(), e.getMessage(), e
                );
            }
        }

        return deleted;
    }
}