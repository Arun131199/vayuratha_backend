package com.vayurathaEcom.vayuecom.service.services;


import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.services.PackageUpsertRequest;

public interface ServicePackageService {
    ApiResponseDto<?> getPackages(Long serviceId, boolean includeInactive);
    ApiResponseDto<?> addPackage(Long serviceId, PackageUpsertRequest request);
    ApiResponseDto<?> updatePackage(Long serviceId, Long packageId, PackageUpsertRequest request);
    ApiResponseDto<?> deactivatePackage(Long serviceId, Long packageId);
}
