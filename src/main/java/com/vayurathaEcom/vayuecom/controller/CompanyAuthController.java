package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.CompanyLoginRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.CompanyUserCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.CompanyAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
}
