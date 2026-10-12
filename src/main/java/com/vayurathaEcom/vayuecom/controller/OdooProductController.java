package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.service.OdooService;

import com.vayurathaEcom.vayuecom.serviceImpl.OdooStockSyncService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/odoo/products")
public class OdooProductController {
    private final OdooService odooService;
    private final OdooStockSyncService stockSyncService;

    public OdooProductController(
            OdooService odooService,
            OdooStockSyncService stockSyncService) {
        this.odooService = odooService;
        this.stockSyncService = stockSyncService;
    }

    @GetMapping
    public ResponseEntity<?> getProducts() {
        return ResponseEntity.ok(odooService.getProducts());
    }

    @GetMapping("/{productId}")
    public ResponseEntity<?> getProduct(@PathVariable Integer productId) {
        return ResponseEntity.ok(odooService.getProduct(productId));
    }

    @PostMapping
    public ResponseEntity<?> createProduct(@RequestBody Map<String, Object> request) {
        String name = (String) request.get("name");
        Number price = (Number) request.get("price");

        if (name == null || name.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "success", false,
                            "message", "Product name is required"
                    ));
        }
        if (price == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "success", false,
                            "message", "Product price is required"
                    ));
        }
        Integer productId =odooService.createProduct(name, price.doubleValue());
        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "Product created in Odoo",
                        "odooProductId", productId
                )
        );
    }

    @PostMapping("/sync-stock")
    public ResponseEntity<?> syncStock() {
        return ResponseEntity.ok(stockSyncService.syncStock());
    }

    @GetMapping("/locations")
    public ResponseEntity<?> getInternalLocations() {
        return ResponseEntity.ok(odooService.getInternalLocations());
    }

    @GetMapping("/{productId}/stock-quants")
    public ResponseEntity<?> getStockQuants(@PathVariable Integer productId) {
        return ResponseEntity.ok(odooService.getStockQuants(productId));
    }


}