package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.notification.NotificationAutomationDtos.RuleUpdateRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.notification.NotificationAutomationService;
import com.vayurathaEcom.vayuecom.service.notification.NotificationRuleService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/notifications")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class AdminNotificationRuleController {

    private final NotificationRuleService ruleService;
    private final NotificationAutomationService automationService;

    @GetMapping("/rules")
    public ResponseEntity<ApiResponseDto<?>> rules() {
        return respond("Rules fetched", ruleService.list());
    }

    @PutMapping("/rules/{segment}")
    public ResponseEntity<ApiResponseDto<?>> update(@PathVariable String segment,
                                                    @Valid @RequestBody RuleUpdateRequest request) {
        return respond("Rule updated", ruleService.update(segment, request, currentAdmin()));
    }

    @GetMapping("/automation/status")
    public ResponseEntity<ApiResponseDto<?>> status() {
        return respond("Automation status", java.util.Map.of("schedulerOn", automationService.schedulerOn()));
    }

    /** dryRun=true only counts who would get a notification. */
    @PostMapping("/automation/run")
    public ResponseEntity<ApiResponseDto<?>> run(
            @RequestParam(defaultValue = "true") boolean dryRun,
            @RequestParam(defaultValue = "false") boolean ignoreWindow) {
        return respond("Automation cycle finished", automationService.runCycle(ignoreWindow, dryRun));
    }

    private String currentAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "unknown";
    }

    private ResponseEntity<ApiResponseDto<?>> respond(String message, Object data) {
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponseDto.builder()
                .success(true)
                .statusCode(HttpStatus.OK.value())
                .message(message)
                .data(data)
                .build());
    }
}