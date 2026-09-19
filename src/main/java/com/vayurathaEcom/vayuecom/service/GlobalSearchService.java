package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface GlobalSearchService {
    ApiResponseDto<?> search(String query);
}