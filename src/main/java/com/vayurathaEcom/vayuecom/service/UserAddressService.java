package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.UserAddressRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface UserAddressService {
    ApiResponseDto<?> addAddress(Long userId,UserAddressRequest request);
    ApiResponseDto<?> updateAddress(Long userId, Long addressId,UserAddressRequest request);
    ApiResponseDto<?> deleteAddress(Long userId, Long addressId);
    ApiResponseDto<?> getUserAddresses(Long userId);
    ApiResponseDto<?> getAddressById(Long userId, Long addressId);
    ApiResponseDto<?> setDefaultAddress(Long userId, Long addressId);
    ApiResponseDto<?> getDefaultAddress(Long userId);
}
