package com.vayurathaEcom.vayuecom.DTO.notification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

public class NotificationDtos {
    private NotificationDtos() {
    }

    public record SyncItem(String type, String id, String name, Integer quantity) {
    }

    public record EngagementSyncRequest(List<SyncItem> cart, List<SyncItem> wishlist) {
    }

    public record AudienceUser(
            Long userId,
            String name,
            String mobile,
            String email,
            boolean hasPushToken,
            int itemCount,
            String itemsSummary,
            LocalDateTime since,
            LocalDateTime lastNotifiedAt
    ) {
    }

    public record SendRequest(
            @NotBlank String segment,
            List<Long> userIds,
            @NotBlank @Size(max = 100) String title,
            @NotBlank @Size(max = 500) String body,
            String imageUrl,
            Integer minAgeHours,
            Boolean force
    ) {
    }

    public record SendResult(int audienceSize, int queued, int skippedNoToken, int skippedCooldown) {
    }

    /** One row of the bell list in the customer app. */
    public record InboxItem(Long id, String title, String body, String imageUrl, String target, Instant sentAt) {
    }

    public record HistoryItem(
            Long id,
            Long userId,
            String userName,
            String segment,
            String title,
            String body,
            String sentBy,
            LocalDateTime createdAt
    ) {
    }


}
