package com.vayurathaEcom.vayuecom.serviceImpl.service;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.services.PackageUpsertRequest;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enitity.services.ServicePackage;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.repository.services.ServicePackageRepository;
import com.vayurathaEcom.vayuecom.service.services.ServicePackageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ServicePackageServiceImpl implements ServicePackageService {
    private final ServiceRepository serviceRepository;
    private final ServicePackageRepository packageRepository;

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getPackages(Long serviceId, boolean includeInactive) {
        if (!serviceRepository.existsById(serviceId)) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Service not found with ID: " + serviceId)
                    .build();
        }

        List<ServicePackage> packages = includeInactive
                ? packageRepository.findByService_IdOrderByDisplayOrderAscIdAsc(serviceId)
                : packageRepository.findByService_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(serviceId);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Packages fetched successfully")
                .data(packages)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> addPackage(Long serviceId, PackageUpsertRequest request) {
        ServiceEntity service = serviceRepository.findById(serviceId).orElse(null);
        if (service == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Service not found with ID: " + serviceId)
                    .build();
        }

        if (request.getName() == null || request.getName().isBlank()) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Package name is required")
                    .build();
        }

        if (request.getPrice() == null || request.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Valid package price is required")
                    .build();
        }

        ServicePackage saved = packageRepository.save(ServicePackage.builder()
                .service(service)
                .name(request.getName().trim())
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .price(request.getPrice())
                .durationMinutes(request.getDurationMinutes())
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 0)
                .active(request.getActive() != null ? request.getActive() : true)
                .build());

        

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("Package added to service")
                .data(saved)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updatePackage(Long serviceId, Long packageId, PackageUpsertRequest request) {
        ServicePackage pkg = packageRepository.findById(packageId).orElse(null);
        if (pkg == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Package not found with ID: " + packageId)
                    .build();
        }

        if (!Long.valueOf(pkg.getService().getId()).equals(serviceId)) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Package does not belong to service ID: " + serviceId)
                    .build();
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            pkg.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            pkg.setDescription(request.getDescription().trim().isEmpty() ? null : request.getDescription().trim());
        }
        if (request.getPrice() != null && request.getPrice().compareTo(BigDecimal.ZERO) > 0) {
            pkg.setPrice(request.getPrice());
        }
        if (request.getDurationMinutes() != null) {
            pkg.setDurationMinutes(request.getDurationMinutes());
        }
        if (request.getDisplayOrder() != null) {
            pkg.setDisplayOrder(request.getDisplayOrder());
        }
        if (request.getActive() != null) {
            pkg.setActive(request.getActive());
        }

        ServicePackage updated = packageRepository.save(pkg);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Package updated successfully")
                .data(updated)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deactivatePackage(Long serviceId, Long packageId) {
        ServicePackage pkg = packageRepository.findById(packageId).orElse(null);
        if (pkg == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Package not found with ID: " + packageId)
                    .build();
        }

        if (!Long.valueOf(pkg.getService().getId()).equals(serviceId)) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Package does not belong to service ID: " + serviceId)
                    .build();
        }

        pkg.setActive(false);
        packageRepository.save(pkg);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Package deactivated")
                .data(null)
                .build();
    }
}
