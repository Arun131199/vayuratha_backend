package com.vayurathaEcom.vayuecom.scheduler;

import com.vayurathaEcom.vayuecom.service.OdooSyncService;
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
public class OdooSyncScheduler {

    private final OdooSyncService odooSyncService;

    @Scheduled(
            fixedDelayString = "${odoo.sync.interval-ms:300000}",
            initialDelay = 10000
    )
    public void syncDashboardData() {
        log.info("Starting scheduled Odoo synchronization");

        try {
            odooSyncService.syncPendingRecords();
            log.info("Odoo synchronization cycle completed");
        } catch (Exception e) {
            log.error("Odoo synchronization cycle failed: {}", e.getMessage(), e);
        }
    }
}