package com.vayurathaEcom.vayuecom.controller.service;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.services.PackageUpsertRequest;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enitity.services.ServicePackage;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.repository.services.ServicePackageRepository;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/services/{serviceId}/packages")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class ServicePackageController {
    private final ServiceRepository serviceRepository;
    private final ServicePackageRepository packageRepository;

    @GetMapping
    public ResponseEntity<ApiResponseDto<List<ServicePackage>>> getPackages(
            @PathVariable Long serviceId,
            @RequestParam(defaultValue = "false") boolean includeInactive
    ) {
        if (!serviceRepository.existsById(serviceId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found");
        }
        List<ServicePackage> list = includeInactive
                ? packageRepository.findByService_IdOrderByDisplayOrderAscIdAsc(serviceId)
                : packageRepository.findByService_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(serviceId);

        return ResponseEntity.ok(ApiResponseDto.<List<ServicePackage>>builder()
                .success(true)
                .statusCode(200)
                .message("Packages fetched successfully")
                .data(list)
                .build());
    }

    @PostMapping
    public ResponseEntity<ApiResponseDto<ServicePackage>> addPackage(
            @PathVariable Long serviceId,
            @RequestBody PackageUpsertRequest req
    ) {
        ServiceEntity service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found"));

        if (req.getName() == null || req.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Package name is required");
        }
        if (req.getPrice() == null || req.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid package price is required");
        }

        ServicePackage saved = packageRepository.save(ServicePackage.builder()
                .service(service)
                .name(req.getName().trim())
                .description(req.getDescription() != null ? req.getDescription().trim() : null)
                .price(req.getPrice())
                .durationMinutes(req.getDurationMinutes())
                .displayOrder(req.getDisplayOrder() != null ? req.getDisplayOrder() : 0)
                .active(req.getActive() != null ? req.getActive() : true)
                .build());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.<ServicePackage>builder()
                        .success(true)
                        .statusCode(201)
                        .message("Package added to service")
                        .data(saved)
                        .build());
    }

    @PatchMapping("/{packageId}")
    public ResponseEntity<ApiResponseDto<ServicePackage>> updatePackage(
            @PathVariable Long serviceId,
            @PathVariable Long packageId,
            @RequestBody PackageUpsertRequest req
    ) {
        ServicePackage pkg = packageRepository.findById(packageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Package not found"));

        if (!Long.valueOf(pkg.getService().getId()).equals(serviceId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Package does not belong to this service");
        }

        if (req.getName() != null && !req.getName().isBlank()) pkg.setName(req.getName().trim());
        if (req.getDescription() != null) pkg.setDescription(req.getDescription().trim());
        if (req.getPrice() != null && req.getPrice().compareTo(BigDecimal.ZERO) > 0) pkg.setPrice(req.getPrice());
        if (req.getDurationMinutes() != null) pkg.setDurationMinutes(req.getDurationMinutes());
        if (req.getDisplayOrder() != null) pkg.setDisplayOrder(req.getDisplayOrder());
        if (req.getActive() != null) pkg.setActive(req.getActive());

        return ResponseEntity.ok(ApiResponseDto.<ServicePackage>builder()
                .success(true)
                .statusCode(200)
                .message("Package updated")
                .data(packageRepository.save(pkg))
                .build());
    }

    @DeleteMapping("/{packageId}")
    public ResponseEntity<ApiResponseDto<Void>> deactivatePackage(
            @PathVariable Long serviceId,
            @PathVariable Long packageId
    ) {
        ServicePackage pkg = packageRepository.findById(packageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Package not found"));

        if (!Long.valueOf(pkg.getService().getId()).equals(serviceId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Package does not belong to this service");
        }

        pkg.setActive(false);
        packageRepository.save(pkg);

        return ResponseEntity.ok(ApiResponseDto.<Void>builder()
                .success(true)
                .statusCode(200)
                .message("Package deactivated")
                .build());
    }
}