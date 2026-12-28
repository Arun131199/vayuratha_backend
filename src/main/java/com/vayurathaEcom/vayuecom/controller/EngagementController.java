package com.vayurathaEcom.vayuecom.controller;


import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.EngagementSyncRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.mobiletest.CurrentUser;
import com.vayurathaEcom.vayuecom.service.notification.EngagementSyncService;
import com.vayurathaEcom.vayuecom.service.notification.NotificationSendService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/engagement")
@RequiredArgsConstructor(onConstructor_ = @Autowired)
@SecurityRequirement(name = "bearerAuth")
public class EngagementController {
    private final EngagementSyncService syncService;
    private final CurrentUser currentUser;
    private final NotificationSendService notifications;

    /** Notifications the admin (or a reminder) sent to the logged-in customer. */
    @GetMapping("/notifications")
    public ResponseEntity<ApiResponseDto<?>> notifications() {
        return ResponseEntity.ok(ApiResponseDto.builder()
                .success(true)
                .statusCode(HttpStatus.OK.value())
                .message("Notifications fetched")
                .data(notifications.inbox(currentUser.id()))
                .build());
    }

    @PostMapping("/sync")
    public ResponseEntity<ApiResponseDto<?>> sync(@RequestBody EngagementSyncRequest request){
        syncService.sync(currentUser.id(),request);
        return ResponseEntity.status(HttpStatus.OK).body(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(HttpStatus.OK.value())
                        .message("Synced")
                        .build()
        );
    }

}
