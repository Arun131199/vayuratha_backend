package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.service.OdooService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
@RequiredArgsConstructor
public class OdooStockPushService {
    private final OdooService odooService;
    private final ProductRepository productRepository;
    private final Map<Integer, Object> productLocks = new ConcurrentHashMap<>();

    public void adjustStock(Long dashboardProductId, int delta) {
        if (dashboardProductId == null || delta == 0) {
            return;
        }

        ProductEntity product = productRepository.findById(dashboardProductId).orElse(null);
        if (product == null || product.getOdooProductId() == null) {
            log.warn(
                    "Odoo stock push skipped: dashboard product {} is not linked to Odoo.",
                    dashboardProductId
            );
            return;
        }

        Integer odooProductId = product.getOdooProductId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            pushDelta(odooProductId, delta);
                        }
                    }
            );
        } else {
            pushDelta(odooProductId, delta);
        }
    }

    private void pushDelta(Integer odooProductId, int delta) {
        Object lock = productLocks.computeIfAbsent(odooProductId, id -> new Object());

        synchronized (lock) {
            try {
                List<Map<String, Object>> quants = odooService.getStockQuants(odooProductId);
                double current = 0;
                for (Map<String, Object> quant : quants) {
                    if (quant.get("quantity") instanceof Number quantity) {
                        current += quantity.doubleValue();
                    }
                }

                double target = Math.max(0, current + delta);
                odooService.updateProductStock(odooProductId, target);

                log.info("Odoo stock updated: Odoo ID={}, Old={}, Delta={}, New={}", odooProductId, current, delta, target
                );
            } catch (Exception e) {
                log.error(
                        "Failed to push stock change to Odoo. Odoo ID={}, Delta={}, Error={}",
                        odooProductId, delta, e.getMessage(), e
                );
            }
        }
    }
}