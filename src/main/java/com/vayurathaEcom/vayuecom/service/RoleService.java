package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.RoleCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.RoleUpdateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface RoleService {
    ApiResponseDto<?> createRole(RoleCreateRequestDto request);
    ApiResponseDto<?> getAllRoles();
    ApiResponseDto<?> getArchivedRoles();
    ApiResponseDto<?> updateRole(Long id, RoleUpdateRequestDto request);
    ApiResponseDto<?> archiveRole(Long id);
    ApiResponseDto<?> restoreRole(Long id);
    ApiResponseDto<?> deleteRole(Long id);
}
