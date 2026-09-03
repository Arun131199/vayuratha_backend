package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.CompanyLoginRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.CompanyUserCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface CompanyAuthService {
    ApiResponseDto<?> login(CompanyLoginRequestDto request);
    ApiResponseDto<?> createCompanyUser(CompanyUserCreateRequestDto request);
}
