package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.TestimonialRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface TestimonialService {
    ApiResponseDto<?> getAll();
    ApiResponseDto<?> getVisible();
    ApiResponseDto<?> create(TestimonialRequest request);
    ApiResponseDto<?> update(Long id, TestimonialRequest request);
    ApiResponseDto<?> toggleVisibility(Long id);
    ApiResponseDto<?> delete(Long id);
    ApiResponseDto<?> importFromGoogle();
}