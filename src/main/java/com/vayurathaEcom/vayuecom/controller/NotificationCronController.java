package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.notification.NotificationAutomationDtos.AutoRunResult;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.notification.NotificationAutomationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
@RequestMapping("/api/internal/notifications")
@RequiredArgsConstructor
public class NotificationCronController {

    private final NotificationAutomationService automationService;

    @Value("${notifications.auto.cron-secret:}")
    private String cronSecret;

    @PostMapping("/run")
    public ResponseEntity<ApiResponseDto<?>> run(
            @RequestHeader(value = "X-Cron-Secret", required = false) String secret) {

        boolean authorized = cronSecret != null && !cronSecret.isBlank() && secret != null
                && MessageDigest.isEqual(
                cronSecret.getBytes(StandardCharsets.UTF_8),
                secret.getBytes(StandardCharsets.UTF_8));

        if (!authorized) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponseDto.builder()
                    .success(false)
                    .statusCode(HttpStatus.FORBIDDEN.value())
                    .message("Forbidden")
                    .build());
        }

        AutoRunResult result = automationService.runCycle(false, false);
        return ResponseEntity.ok(ApiResponseDto.builder()
                .success(true)
                .statusCode(HttpStatus.OK.value())
                .message(result.message())
                .data(result)
                .build());
    }
}