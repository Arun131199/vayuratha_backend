package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.CartItemType;

public interface CartService {
    ApiResponseDto<?> addToCart(Long userId, CartItemType itemType, Long itemId);
    ApiResponseDto<?> updateQuantity(Long userId, CartItemType itemType, Long itemId, Integer quantity);
    ApiResponseDto<?> removeFromCart(Long userId, CartItemType itemType, Long itemId);
    ApiResponseDto<?> getUserCart(Long userId);
    ApiResponseDto<?> clearCart(Long userId);
    ApiResponseDto<?> getCartCount(Long userId);
    ApiResponseDto<?> isInCart(Long userId, CartItemType itemType, Long itemId);
}
