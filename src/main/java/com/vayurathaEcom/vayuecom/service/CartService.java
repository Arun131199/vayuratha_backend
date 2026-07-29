package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface CartService {
    ApiResponseDto<?> addToCart(Long userId,Long  serviceId);

    ApiResponseDto<?> removeFromCart(Long userId,Long  serviceId);

    ApiResponseDto<?> getUserCart(Long userId);

    ApiResponseDto<?> clearCart(Long userId);

    ApiResponseDto<?> getCartCount(Long userId);

    ApiResponseDto<?> isInCart(Long userId, Long serviceId);
}
