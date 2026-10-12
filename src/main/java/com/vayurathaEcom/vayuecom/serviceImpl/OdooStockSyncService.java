package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.service.OdooService;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pulls changes made in Odoo (name, price, stock, archive) into the dashboard.
 * Matching is done only through ProductEntity.odooProductId.
 */
@Service
@Slf4j
public class OdooStockSyncService {

    private final OdooService odooService;
    private final ProductRepository productRepository;

    public OdooStockSyncService(
            OdooService odooService,
            ProductRepository productRepository) {
        this.odooService = odooService;
        this.productRepository = productRepository;
    }

    /** Manual trigger: fetches products from Odoo and applies them. */
    @Transactional
    public Map<String, Object> syncStock() {
        List<Map<String, Object>> odooProducts = odooService.getProducts();
        if (odooProducts == null) {
            throw new IllegalStateException("Could not fetch products from Odoo");
        }
        return syncFromOdoo(odooProducts);
    }

    /** Applies an already fetched Odoo product list to the dashboard. */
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

        Map<String, Object> response = new HashMap<>();
        response.put("success", failed == 0);
        response.put("updated", updated);
        response.put("unchanged", unchanged);
        response.put("notLinked", notLinked);
        response.put("failed", failed);
        response.put("message", "Odoo to dashboard sync completed");

        log.info("========== ODOO -> DASHBOARD SYNC SUMMARY ==========");
        log.info("Updated    : {}", updated);
        log.info("Unchanged  : {}", unchanged);
        log.info("Not linked : {} (Odoo products without a dashboard product)", notLinked);
        log.info("Failed     : {}", failed);
        log.info("====================================================");

        return response;
    }
}