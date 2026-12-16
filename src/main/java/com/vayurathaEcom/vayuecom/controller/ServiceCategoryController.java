package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.ServiceCategoryDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceCategory;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.repository.services.ServiceCategoryRepository;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@RestController
@RequestMapping("/api/v1/service-categories")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class ServiceCategoryController {
    private final ServiceCategoryRepository categoryRepository;
    private final ServiceRepository serviceRepository;
    private final CloudinaryService cloudinaryService;
    private final ObjectMapper objectMapper;

    @GetMapping
    public ResponseEntity<ApiResponseDto<List<ServiceCategoryResponse>>> getActiveCategories() {
        List<ServiceCategoryResponse> list = categoryRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(this::toResponse)
                .toList();
        return ok("Service categories fetched successfully", list);
    }

    @GetMapping("/{categoryId}/services")
    public ResponseEntity<ApiResponseDto<List<ServiceEntity>>> getServicesByCategory(
            @PathVariable Long categoryId
    ) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Service category not found");
        }
        List<ServiceEntity> services = serviceRepository.findByServiceCategory_IdAndActiveTrue(categoryId);
        return ok("Services for category fetched successfully", services);
    }

    // --- ADMIN DASHBOARD ENDPOINTS ---

    @GetMapping("/admin/all")
    public ResponseEntity<ApiResponseDto<List<ServiceCategoryResponse>>> getAllCategoriesForAdmin() {
        List<ServiceCategoryResponse> list = categoryRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
        return ok("All service categories fetched", list);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<ServiceCategoryResponse>> createCategoryWithImage(
            @RequestPart("data") String dataJson,
            @RequestPart(value = "image", required = false) MultipartFile image
    ) {
        CreateServiceCategoryRequest req;
        try {
            req = objectMapper.readValue(dataJson, CreateServiceCategoryRequest.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid JSON payload");
        }

        if (req.name() == null || req.name().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category name is required");
        }
        if (categoryRepository.existsByNameIgnoreCase(req.name().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category already exists");
        }

        String uploadedUrl = req.imageUrl();
        if (image != null && !image.isEmpty()) {
            uploadedUrl = cloudinaryService.uploadFile(image, "service-categories");
        }

        ServiceCategory saved = categoryRepository.save(ServiceCategory.builder()
                .name(req.name().trim())
                .description(req.description() != null ? req.description().trim() : null)
                .imageUrl(uploadedUrl)
                .active(true)
                .build());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.<ServiceCategoryResponse>builder()
                        .success(true)
                        .statusCode(201)
                        .message("Service category created")
                        .data(toResponse(saved))
                        .build());
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponseDto<ServiceCategoryResponse>> createCategoryJson(
            @Valid @RequestBody CreateServiceCategoryRequest req
    ) {
        if (categoryRepository.existsByNameIgnoreCase(req.name().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category already exists");
        }

        ServiceCategory saved = categoryRepository.save(ServiceCategory.builder()
                .name(req.name().trim())
                .description(req.description() != null ? req.description().trim() : null)
                .imageUrl(req.imageUrl())
                .active(true)
                .build());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.<ServiceCategoryResponse>builder()
                        .success(true)
                        .statusCode(201)
                        .message("Service category created")
                        .data(toResponse(saved))
                        .build());
    }

    /** Edit with a new image. Without an image the JSON version below is used. */
    @PatchMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<ApiResponseDto<ServiceCategoryResponse>> updateCategoryWithImage(
            @PathVariable Long id,
            @RequestPart("data") String dataJson,
            @RequestPart(value = "image", required = false) MultipartFile image
    ) {
        UpdateServiceCategoryRequest req;
        try {
            req = objectMapper.readValue(dataJson, UpdateServiceCategoryRequest.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid JSON payload");
        }
        ServiceCategory cat = applyUpdate(id, req);
        if (image != null && !image.isEmpty()) {
            cat.setImageUrl(cloudinaryService.uploadFile(image, "service-categories"));
        }
        return ok("Category updated", toResponse(categoryRepository.save(cat)));
    }

    @PatchMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Transactional
    public ResponseEntity<ApiResponseDto<ServiceCategoryResponse>> updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody UpdateServiceCategoryRequest req
    ) {
        return ok("Category updated", toResponse(categoryRepository.save(applyUpdate(id, req))));
    }

    private ServiceCategory applyUpdate(Long id, UpdateServiceCategoryRequest req) {
        ServiceCategory cat = categoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));

        if (req.name() != null && !req.name().isBlank()) {
            String name = req.name().trim();
            if (name.length() < 2 || name.length() > 100) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category name must be 2 to 100 letters");
            }
            categoryRepository.findByNameIgnoreCase(name)
                    .filter(other -> !other.getId().equals(id))
                    .ifPresent(other -> {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Category already exists");
                    });
            if (!name.equals(cat.getName())) {
                // Services keep a copy of the category name
                serviceRepository.renameCategory(id, name);
            }
            cat.setName(name);
        }
        if (req.description() != null) {
            String description = req.description().trim();
            if (description.length() > 200) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description can have up to 200 letters");
            }
            cat.setDescription(description.isEmpty() ? null : description);
        }
        if (req.imageUrl() != null) {
            cat.setImageUrl(req.imageUrl());
        }
        if (req.active() != null) {
            cat.setActive(req.active());
        }
        return cat;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<Void>> deleteCategory(@PathVariable Long id) {
        ServiceCategory cat = categoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
        cat.setActive(false);
        categoryRepository.save(cat);
        return ok("Category deactivated", null);
    }

    private ServiceCategoryResponse toResponse(ServiceCategory c) {
        long count = serviceRepository.countByServiceCategory_IdAndActiveTrue(c.getId());
        return new ServiceCategoryResponse(
                c.getId(),
                c.getName(),
                c.getDescription(),
                c.getImageUrl(),
                c.getActive(),
                count,
                c.getCreatedAt()
        );
    }

    private <T> ResponseEntity<ApiResponseDto<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponseDto.<T>builder()
                .success(true)
                .statusCode(HttpStatus.OK.value())
                .message(message)
                .data(data)
                .build());
    }
}
