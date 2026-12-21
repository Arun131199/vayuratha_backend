package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.SendRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.NotificationSegment;
import com.vayurathaEcom.vayuecom.service.notification.NotificationAudienceService;
import com.vayurathaEcom.vayuecom.service.notification.NotificationSendService;
import com.vayurathaEcom.vayuecom.serviceImpl.NotificationBroadcastService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/notifications")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class AdminNotificationController {
    private final NotificationAudienceService audienceService;
    private final NotificationSendService sendService;
    private final NotificationBroadcastService broadcastService;

    public record BroadcastRequest(
            @NotBlank @Size(max = 100) String title,
            @NotBlank @Size(max = 500) String body,
            String imageUrl,
            String targetScreen
    ) {
    }

    @GetMapping("/audience")
    public ResponseEntity<ApiResponseDto<?>> audience(
            @RequestParam String segment,
            @RequestParam(defaultValue = "0") int minAgeHours) {
        NotificationSegment parsed = NotificationSegment.from(segment);
        return respond("Audience fetched", audienceService.audience(parsed, minAgeHours));
    }

    @PostMapping("/send")
    public ResponseEntity<ApiResponseDto<?>> send(@Valid @RequestBody SendRequest request) {
        return respond("Notification queued", sendService.send(request, currentAdmin()));
    }

    @PostMapping("/broadcast")
    public ResponseEntity<ApiResponseDto<?>> broadcast(@Valid @RequestBody BroadcastRequest request) {
        int recipients = broadcastService.broadcastOffer(
                request.title().trim(),
                request.body().trim(),
                request.imageUrl(),
                request.targetScreen(),
                Map.of("type", "PROMO_OFFER"),
                currentAdmin()
        );
        if (recipients == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No user has notifications turned on in the app yet, so nobody can get this offer.");
        }
        String message = "Offer sent to " + recipients + " user(s)";
        return respond(message, Map.of("success", true, "message", message, "totalUsers", recipients));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponseDto<?>> history() {
        return respond("History fetched", sendService.history());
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