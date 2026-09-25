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
