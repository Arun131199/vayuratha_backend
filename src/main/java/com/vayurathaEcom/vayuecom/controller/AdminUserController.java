package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import com.vayurathaEcom.vayuecom.serviceImpl.MobileUserAdminService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/mobile-users")
@RequiredArgsConstructor
public class AdminUserController {
    private final UserRepository userRepository;
    private final MobileUserAdminService mobileUserAdminService;
    private final com.vayurathaEcom.vayuecom.service.CustomerHistoryService historyService;

    /**
     * SecurityConfig currently permits /api/admin/** to everyone and method security is not
     * enabled, so these endpoints check the caller's permission themselves.
     */
    private static boolean hasPermission(String permission) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> ("PERMISSION_" + permission).equals(a.getAuthority())
                        || "ROLE_SUPER_ADMIN".equalsIgnoreCase(a.getAuthority())
                        || "ROLE_ADMIN".equalsIgnoreCase(a.getAuthority()));
    }

    private static <T> ResponseEntity<T> forbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    /** Body: { "exportType": "EXCEL" | "CSV" | "PDF", "userIds": [1, 2] (optional) } */
    @PostMapping("/export")
    public ResponseEntity<byte[]> exportUsers(@RequestBody Map<String, Object> body) {
        if (!hasPermission("USER_READ")) return forbidden();

        ExportType exportType;
        try {
            exportType = ExportType.valueOf(String.valueOf(body.get("exportType")).toUpperCase());
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
        List<Long> userIds = body.get("userIds") instanceof List<?> ids
                ? ids.stream().map(id -> Long.valueOf(String.valueOf(id))).toList()
                : List.of();

        byte[] content = mobileUserAdminService.exportUsers(exportType, userIds).readAllBytes();
        String ext = switch (exportType) { case EXCEL -> "xlsx"; case PDF -> "pdf"; case CSV -> "csv"; };
        String type = switch (exportType) {
            case EXCEL -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case PDF -> "application/pdf";
            case CSV -> "text/csv";
        };
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=mobile_users." + ext)
                .header(HttpHeaders.CONTENT_TYPE, type)
                .body(content);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> importUsers(@RequestParam("file") MultipartFile file) {
        if (!hasPermission("USER_WRITE")) return forbidden();

        var result = mobileUserAdminService.importUsers(file);
        // summary only: the created User entities (password hash etc.) are not sent back
        Map<String, Object> summary = Map.of(
                "totalRows", result.getTotalRows(),
                "successCount", result.getSuccessCount(),
                "failedCount", result.getFailedCount(),
                "skippedCount", result.getSkippedCount(),
                "errors", result.getErrors());
        return ResponseEntity.ok(ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message(String.format("Import done. Success: %d, Failed: %d",
                        result.getSuccessCount(), result.getFailedCount()))
                .data(summary)
                .build());
    }

    @GetMapping("/import/download-template")
    public ResponseEntity<byte[]> downloadTemplate() {
        String content = "Name,Email,Mobile\nKarthik Raj,karthik.raj@example.com,9876543210\n";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=mobile_users_import_template.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponseDto<?>> getMobileUsers(){
        List<User> users = userRepository.findAll();

        List<?> result=users.stream().map(user -> Map.of(
                "id", user.getId(),
                "name", user.getName(),
                "email", user.getEmail(),
                "mobile", user.getMobile() != null ? user.getMobile() : "",
                "profileImage",
                user.getProfileImage() != null
                        ? user.getProfileImage() : "",
                "referralCode",
                user.getReferralCode() != null
                        ? user.getReferralCode() : "",
                "referralCount",
                userRepository.countByReferredBy_Id(user.getId()),
                "active",
                Boolean.TRUE.equals(user.getActive()),
                "createdAt", user.getCreatedAt().toString()
        )).toList();
        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message("Mobile app users fetched successfully")
                        .data(result)
                        .build()
        );
    }


    /** Orders, bookings, courses, reviews … of one customer. SecurityConfig: USER_READ. */
    @GetMapping("/{userId}/history")
    public ResponseEntity<ApiResponseDto<?>> history(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200).message("Customer history")
                .data(historyService.history(userId)).build());
    }

    @GetMapping("/{userId}/referrals")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponseDto<?>> getUserReferrals( @PathVariable Long userId) {
        List<User> referrals =userRepository.findByReferredBy_Id(userId);
        List<?> result = referrals.stream()
                .map(user -> java.util.Map.of(
                        "id", user.getId(),
                        "name", user.getName(),
                        "email", user.getEmail(),
                        "mobile", user.getMobile() != null ? user.getMobile() : "",
                        "referralCode", user.getReferralCode() != null ? user.getReferralCode() : "",
                        "registeredAt", user.getCreatedAt().toString()
                ))
                .toList();

        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message("Referred users fetched successfully")
                        .data(result)
                        .build()
        );
    }

}
