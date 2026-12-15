package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.CompanyAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class CompanyAuthController {

    private final CompanyAuthService companyAuthService;
    private final com.vayurathaEcom.vayuecom.serviceImpl.CompanyUserAdminService companyUserAdminService;

    @PostMapping("/api/admin/auth/login")
    public ResponseEntity<ApiResponseDto<?>> login(@Valid @RequestBody CompanyLoginRequestDto request) {
        return toResponseEntity(companyAuthService.login(request));
    }

    @PostMapping("/api/admin/users")
    public ResponseEntity<ApiResponseDto<?>> createCompanyUser(@Valid @RequestBody CompanyUserCreateRequestDto request) {
        return toResponseEntity(companyAuthService.createCompanyUser(request));
    }

    private ResponseEntity<ApiResponseDto<?>> toResponseEntity(ApiResponseDto<?> response) {
        HttpStatus status = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @GetMapping("/api/admin/users")
    public ResponseEntity<ApiResponseDto<?>> getAllCompanyUsers() {
        return toResponseEntity(companyAuthService.getAllCompanyUsers());
    }

    @PutMapping("/api/admin/users/{id}")
    public ResponseEntity<ApiResponseDto<?>> updateCompanyUser(@PathVariable Long id, @RequestBody CompanyUserUpdateRequestDto request) {
        return toResponseEntity(companyAuthService.updateCompanyUser(id, request));
    }

    @GetMapping("/api/admin/users/archived")
    public ResponseEntity<ApiResponseDto<?>> getArchivedCompanyUsers() {
        return toResponseEntity(companyAuthService.getArchivedCompanyUsers());
    }

    /**
     * SecurityConfig currently permits /api/admin/** before the COMPANY_USER rules are reached,
     * so export/import check the caller's permission themselves.
     */
    private static boolean hasPermission(Authentication auth, String permission) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> ("PERMISSION_" + permission).equals(a.getAuthority())
                        || "ROLE_SUPER_ADMIN".equalsIgnoreCase(a.getAuthority())
                        || "ROLE_ADMIN".equalsIgnoreCase(a.getAuthority()));
    }

    /** Body: { "exportType": "EXCEL" | "CSV" | "PDF", "userIds": [1, 2] (optional) } */
    @PostMapping("/api/admin/users/export")
    public ResponseEntity<byte[]> exportCompanyUsers(@RequestBody java.util.Map<String, Object> body,
                                                     Authentication authentication) {
        if (!hasPermission(authentication, "COMPANY_USER_READ")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        com.vayurathaEcom.vayuecom.enums.ExportType exportType;
        try {
            exportType = com.vayurathaEcom.vayuecom.enums.ExportType.valueOf(
                    String.valueOf(body.get("exportType")).toUpperCase());
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
        java.util.List<Long> userIds = body.get("userIds") instanceof java.util.List<?> ids
                ? ids.stream().map(id -> Long.valueOf(String.valueOf(id))).toList()
                : java.util.List.of();

        byte[] content = companyUserAdminService.exportUsers(exportType, userIds).readAllBytes();
        String ext = switch (exportType) { case EXCEL -> "xlsx"; case PDF -> "pdf"; case CSV -> "csv"; };
        String type = switch (exportType) {
            case EXCEL -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case PDF -> "application/pdf";
            case CSV -> "text/csv";
        };
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=dashboard_users." + ext)
                .header(org.springframework.http.HttpHeaders.CONTENT_TYPE, type)
                .body(content);
    }

    @PostMapping(value = "/api/admin/users/import", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> importCompanyUsers(
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            Authentication authentication) {
        if (!hasPermission(authentication, "COMPANY_USER_WRITE")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        var result = companyUserAdminService.importUsers(file);
        // summary only: the created users (with password hashes) are not sent back
        java.util.Map<String, Object> summary = java.util.Map.of(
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

    @GetMapping("/api/admin/users/import/download-template")
    public ResponseEntity<byte[]> downloadCompanyUserTemplate() {
        String content = "Name,Email,Role,Password\nPriya Kumar,priya.kumar@example.com,STAFF,ChangeMe@123\n";
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=dashboard_users_import_template.csv")
                .contentType(org.springframework.http.MediaType.parseMediaType("text/csv"))
                .body(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @PatchMapping("/api/admin/users/{id}/archive")
    public ResponseEntity<ApiResponseDto<?>> archiveCompanyUser(@PathVariable Long id, Authentication authentication) {
        return toResponseEntity(companyAuthService.archiveCompanyUser(id, authentication.getName()));
    }

    @PatchMapping("/api/admin/users/{id}/restore")
    public ResponseEntity<ApiResponseDto<?>> restoreCompanyUser(@PathVariable Long id) {
        return toResponseEntity(companyAuthService.restoreCompanyUser(id));
    }

    @DeleteMapping("/api/admin/users/{id}")
    public ResponseEntity<ApiResponseDto<?>> deleteCompanyUser(@PathVariable Long id) {
        return toResponseEntity(companyAuthService.deleteCompanyUser(id));
    }

    @GetMapping("/api/admin/users/{id}")
    public ResponseEntity<ApiResponseDto<?>> getCompanyUserById(@PathVariable Long id) {
        ApiResponseDto<?> response = companyAuthService.getCompanyUserById(id);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PatchMapping("/api/admin/auth/change-password")
    public ResponseEntity<ApiResponseDto<?>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(companyAuthService.changePassword(authentication.getName(), request));
    }

    @PatchMapping("/api/admin/auth/two-factor")
    public ResponseEntity<ApiResponseDto<?>> toggleTwoFactor(
            @RequestBody ToggleTwoFactorRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(companyAuthService.toggleTwoFactor(authentication.getName(), request.isEnabled(), request.getOtp()));
    }

    @GetMapping("/api/admin/auth/me")
    public ResponseEntity<ApiResponseDto<?>> getCurrentUser(Authentication authentication) {
        return ResponseEntity.ok(companyAuthService.getCurrentUser(authentication.getName()));
    }

    @PostMapping("/api/admin/auth/login/verify-device")
    public ResponseEntity<ApiResponseDto<?>> verifyDeviceLogin(@Valid @RequestBody VerifyDeviceLoginRequest request) {
        return ResponseEntity.ok(companyAuthService.verifyDeviceLogin(request));
    }

    @PostMapping("/api/admin/auth/logout")
    public ResponseEntity<ApiResponseDto<?>> logout(Authentication authentication) {
        return ResponseEntity.ok(companyAuthService.logout(authentication.getName()));
    }

    @GetMapping("/api/admin/users/{id}/login-history")
    public ResponseEntity<ApiResponseDto<?>> getLoginHistory(@PathVariable Long id) {
        return ResponseEntity.ok(companyAuthService.getLoginHistory(id));
    }
}
