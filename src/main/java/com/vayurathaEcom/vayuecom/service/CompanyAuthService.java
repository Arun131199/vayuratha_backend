package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.ChangePasswordRequest;
import com.vayurathaEcom.vayuecom.DTO.request.CompanyLoginRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.CompanyUserCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.CompanyUserUpdateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface CompanyAuthService {
    ApiResponseDto<?> login(CompanyLoginRequestDto request);
    ApiResponseDto<?> createCompanyUser(CompanyUserCreateRequestDto request);
    ApiResponseDto<?> getAllCompanyUsers();
    ApiResponseDto<?> updateCompanyUser(Long id, CompanyUserUpdateRequestDto request);
    ApiResponseDto<?> deleteCompanyUser(Long id);
    ApiResponseDto<?> getCompanyUserById(Long id);
    ApiResponseDto<?> changePassword(String currentUserEmail, ChangePasswordRequest request);
    ApiResponseDto<?> toggleTwoFactor(String currentUserEmail, boolean enabled, String otp);
    ApiResponseDto<?> getCurrentUser(String currentUserEmail);
}
