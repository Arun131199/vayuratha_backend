package com.vayurathaEcom.vayuecom.DTO.notification;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Map;

public final class NotificationAutomationDtos {

    private NotificationAutomationDtos() {
    }

    public record RuleResponse(
            String segment,
            boolean enabled,
            String title,
            String body,
            int delayHours,
            int repeatHours,
            int maxReminders,
            int maxAgeHours,
            LocalDateTime updatedAt,
            String updatedBy
    ) {
    }

    public record RuleUpdateRequest(
            @NotNull Boolean enabled,
            @NotBlank @Size(max = 100) String title,
            @NotBlank @Size(max = 500) String body,
            @NotNull @Min(0) @Max(720) Integer delayHours,
            @NotNull @Min(1) @Max(720) Integer repeatHours,
            @NotNull @Min(1) @Max(10) Integer maxReminders,
            @NotNull @Min(1) @Max(2160) Integer maxAgeHours
    ) {
    }

    public record AutoRunResult(
            boolean ran,
            String message,
            int queued,
            Map<String, Integer> perSegment
    ) {
    }
}