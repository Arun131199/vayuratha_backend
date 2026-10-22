package com.vayurathaEcom.vayuecom.util;

import com.vayurathaEcom.vayuecom.serviceImpl.OdooStockSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "odoo.sync.enabled",
        havingValue = "true",
        matchIfMissing = false
)
public class OdooStockSyncScheduler {

    private final OdooStockSyncService stockSyncService;

    @Scheduled(
            fixedDelayString = "${odoo.sync.interval-ms:300000}",
            initialDelayString = "${odoo.sync.initial-delay-ms:10000}"
    )
    public void syncOdooStockAutomatically() {
        try {
            log.info("Starting automatic Odoo stock sync");

            Object result = stockSyncService.syncStock();

            log.info("Automatic Odoo stock sync completed: {}", result);

        } catch (Exception e) {
            log.error("Automatic Odoo stock sync failed", e);
        }
    }
}