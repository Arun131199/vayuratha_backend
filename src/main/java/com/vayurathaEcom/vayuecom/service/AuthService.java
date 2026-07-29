package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.GoogleAuthRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.LoginRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.RegisterRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import org.springframework.http.ResponseEntity;

public interface AuthService {
    ApiResponseDto<?> register(RegisterRequestDto registerRequestDto);
    ApiResponseDto<?> login(LoginRequestDto request);
    ResponseEntity<ApiResponseDto<?>> googleAuth(GoogleAuthRequestDto request);
}
