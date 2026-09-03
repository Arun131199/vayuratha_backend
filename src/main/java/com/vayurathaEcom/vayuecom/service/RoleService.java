package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.RoleCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface RoleService {
    ApiResponseDto<?> createRole(RoleCreateRequestDto request);
    ApiResponseDto<?> getAllRoles();
}
