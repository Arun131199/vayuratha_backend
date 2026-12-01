package com.vayurathaEcom.vayuecom.service.notification;

import com.vayurathaEcom.vayuecom.DTO.notification.NotificationAutomationDtos.AutoRunResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notifications.auto.scheduler-enabled", havingValue = "true")
public class NotificationScheduler {

    private final NotificationAutomationService automationService;

    @Scheduled(
            fixedDelayString = "${notifications.auto.interval-ms:900000}",
            initialDelayString = "${notifications.auto.initial-delay-ms:120000}")
    public void run() {
        try {
            AutoRunResult result = automationService.runCycle(false, false);
            log.info("Scheduled notification cycle: ran={}, queued={}, message={}",
                    result.ran(), result.queued(), result.message());
        } catch (Exception error) {
            log.error("Scheduled notification cycle failed", error);
        }
    }
}