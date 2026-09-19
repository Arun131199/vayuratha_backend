package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.ReplacementStatus;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface OrderReplacementService {
    ApiResponseDto<?> createReplacement(Long orderId, Long userId, String reason, List<MultipartFile> images);
    ApiResponseDto<?> getMyReplacements(Long userId);
    ApiResponseDto<?> getAllReplacements();
    ApiResponseDto<?> updateStatus(Long id, ReplacementStatus status, String adminNotes);
}