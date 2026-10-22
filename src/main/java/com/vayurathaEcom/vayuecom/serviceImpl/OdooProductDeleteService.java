package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.service.OdooService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Slf4j
@RequiredArgsConstructor
public class OdooProductDeleteService {

    private final OdooService odooService;

    public void removeFromOdoo(Integer odooProductId) {
        if (odooProductId == null) {
            log.info("Odoo delete skipped: dashboard product was not linked to Odoo.");
            return;
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            delete(odooProductId);
                        }
                    }
            );
        } else {
            delete(odooProductId);
        }
    }

    private void delete(Integer odooProductId) {
        try {
            String result = odooService.deleteProduct(odooProductId);
            log.info("Odoo product {} -> {}", odooProductId, result);
        } catch (Exception e) {
            log.error(
                    "Failed to remove Odoo product {} after dashboard delete: {}",
                    odooProductId, e.getMessage(), e
            );
        }
    }
}