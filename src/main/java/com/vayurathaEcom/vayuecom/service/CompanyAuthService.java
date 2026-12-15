package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface CompanyAuthService {
    ApiResponseDto<?> login(CompanyLoginRequestDto request);
    ApiResponseDto<?> createCompanyUser(CompanyUserCreateRequestDto request);
    ApiResponseDto<?> getAllCompanyUsers();
    ApiResponseDto<?> updateCompanyUser(Long id, CompanyUserUpdateRequestDto request);
    ApiResponseDto<?> deleteCompanyUser(Long id);
    ApiResponseDto<?> getArchivedCompanyUsers();
    ApiResponseDto<?> archiveCompanyUser(Long id, String currentUserEmail);
    ApiResponseDto<?> restoreCompanyUser(Long id);
    ApiResponseDto<?> getCompanyUserById(Long id);
    ApiResponseDto<?> changePassword(String currentUserEmail, ChangePasswordRequest request);
    ApiResponseDto<?> toggleTwoFactor(String currentUserEmail, boolean enabled, String otp);
    ApiResponseDto<?> getCurrentUser(String currentUserEmail);
    ApiResponseDto<?> verifyDeviceLogin(VerifyDeviceLoginRequest request);
    ApiResponseDto<?> logout(String currentUserEmail);
    ApiResponseDto<?> getLoginHistory(Long userId);
}
