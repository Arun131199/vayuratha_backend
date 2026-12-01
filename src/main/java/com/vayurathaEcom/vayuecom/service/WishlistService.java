package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.WishlistItemType;

public interface WishlistService {
    ApiResponseDto<?> toggle(Long userId, WishlistItemType itemType, Long itemId);
    ApiResponseDto<?> getUserWishList(Long userId);
    ApiResponseDto<?> isWishListed(Long userId, WishlistItemType itemType, Long itemId);
    ApiResponseDto<?> remove(Long userId, WishlistItemType itemType, Long itemId);
    ApiResponseDto<?> clearWhishList(Long userId);
    ApiResponseDto<?> getWishListCount(Long userId);
    ApiResponseDto<?> getUserProfileSummary(Long userId);

}
