package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.OtpVerifyRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.SendOtpRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.OtpType;

public interface OtpService {
 ApiResponseDto<?> sendOtp(String identifier,OtpType otpType);
 ApiResponseDto<?> verifyOtp(OtpVerifyRequestDto request );
 boolean isVerified(String identifier,OtpType otpType);
 /** Call after the OTP was used (password reset, login …) so it cannot be used again. */
 void consume(String identifier,OtpType otpType);
}
