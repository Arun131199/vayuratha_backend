package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface WishlistService {
    ApiResponseDto<?> toggle(Long userId,Long serviceId);
    ApiResponseDto<?> getUserWishList(Long userId);
    ApiResponseDto<?> isWishListed(Long userId,Long serviceId);
    ApiResponseDto<?> clearWhishList(Long userId);
    ApiResponseDto<?> getWishListCount(Long userId);
    ApiResponseDto<?> getUserProfileSummary(Long userId);
}
