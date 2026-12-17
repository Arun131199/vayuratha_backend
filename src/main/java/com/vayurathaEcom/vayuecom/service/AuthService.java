package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import org.springframework.http.ResponseEntity;

public interface AuthService {
    ApiResponseDto<?> register(RegisterRequestDto registerRequestDto);
    ApiResponseDto<?> login(LoginRequestDto request);
    ResponseEntity<ApiResponseDto<?>> googleAuth(GoogleAuthRequestDto request);
    ApiResponseDto<?> refreshToken(String refreshToken, boolean keepSession);
    ApiResponseDto<?> logout(String refreshToken);
    ApiResponseDto<?> updateProfile(UpdateProfileRequest request);
    ApiResponseDto<?> deleteAccount(Long userId);
    ApiResponseDto<?> resetPassword(ResetPasswordRequest request);
}
