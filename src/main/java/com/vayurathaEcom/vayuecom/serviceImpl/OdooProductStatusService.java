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
public class OdooProductStatusService {

    private final OdooService odooService;

    public void archiveInOdoo(Integer odooProductId) {
        schedule(odooProductId, false);
    }

    public void restoreInOdoo(Integer odooProductId) {
        schedule(odooProductId, true);
    }

    private void schedule(Integer odooProductId, boolean active) {
        if (odooProductId == null) {
            log.info("Odoo status change skipped: dashboard product is not linked to Odoo.");
            return;
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            apply(odooProductId, active);
                        }
                    }
            );
        } else {
            apply(odooProductId, active);
        }
    }

    private void apply(Integer odooProductId, boolean active) {
        try {
            odooService.setProductActive(odooProductId, active);
        } catch (Exception e) {
            log.error(
                    "Failed to {} Odoo product {}: {}",
                    active ? "unarchive" : "archive", odooProductId, e.getMessage(), e
            );
        }
    }
}