package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import org.springframework.http.ResponseEntity;

public interface AuthService {
    ApiResponseDto<?> register(RegisterRequestDto registerRequestDto);
    ApiResponseDto<?> login(LoginRequestDto request);
    /** Why this number can't log in with an OTP; null when it can. */
    ApiResponseDto<?> mobileLoginProblem(String mobile);
    ApiResponseDto<?> loginWithMobile(MobileOtpRequest request);
    /** Saves the number a logged-in customer proved with an OTP. */
    ApiResponseDto<?> verifyMobile(Long userId, MobileOtpRequest request);
    ResponseEntity<ApiResponseDto<?>> googleAuth(GoogleAuthRequestDto request);
    ApiResponseDto<?> refreshToken(String refreshToken, boolean keepSession);
    ApiResponseDto<?> logout(String refreshToken);
    ApiResponseDto<?> updateProfile(UpdateProfileRequest request);
    ApiResponseDto<?> deleteAccount(Long userId);
    ApiResponseDto<?> resetPassword(ResetPasswordRequest request);
}
