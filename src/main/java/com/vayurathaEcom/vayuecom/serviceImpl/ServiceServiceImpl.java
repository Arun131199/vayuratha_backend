package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.ServiceRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.ServiceSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.PageResponse;
import com.vayurathaEcom.vayuecom.DTO.response.ServiceResponseDTO;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceCategory;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.mapper.ServiceMapper;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.repository.services.ServiceCategoryRepository;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.service.SerivceServices;
import com.vayurathaEcom.vayuecom.specification.ServiceSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.data.domain.Pageable;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ServiceServiceImpl implements SerivceServices {

    private final ServiceRepository repository;
    private final CloudinaryService cloudinaryService;
    private final CloudinaryServiceImpl cloudinaryServiceImpl;
    private static final String FOLDER = "services";
    private final FileExportImportService fileService;
    private final ServiceCategoryRepository categoryRepository;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "updatedAt",
            "serviceName", "serviceId"
    );

    private static final String DEFAULT_PLACEHOLDER_IMAGE ="https://via.placeholder.com/400x300.png?text=No+Image";

    @Override
    @Transactional
    public ApiResponseDto<?> createService(ServiceRequestDTO dto, MultipartFile serviceImage, List<MultipartFile> photos) {
        ServiceCategory resolvedCategory = resolveCategory(dto);

        String imageUrl = null;
        if (serviceImage != null && !serviceImage.isEmpty()) {
            imageUrl = cloudinaryService.uploadFile(serviceImage, FOLDER);
        }

        List<String> photoUrls = cloudinaryService.uploadFiles(photos, FOLDER);

        String serviceId = generateServiceId();
        ServiceEntity entity = ServiceEntity.builder()
                .serviceId(serviceId)
                .serviceName(dto.getServiceName())
                .aboutService(dto.getAboutService())
                .useCases(dto.getUseCases())
                .traditionalSpecific(dto.getTraditionalSpecific())
                .droneSpecific(dto.getDroneSpecific())
                .serviceCategory(resolvedCategory)
                .category(resolvedCategory != null ? resolvedCategory.getName() : dto.getCategory())
                .serviceImage(imageUrl)
                .photos(photoUrls)
                .build();

        ServiceEntity saved = repository.save(entity);
        log.info("Service created: {}", saved.getServiceId());

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("Service created successfully")
                .data(saved)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateService(Long id, ServiceRequestDTO dto, MultipartFile newImage, List<MultipartFile> newPhotos) {
        ServiceEntity entity = repository.findById(id).orElse(null);
        if (entity == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Service not found")
                    .build();
        }

        ServiceCategory resolvedCategory = resolveCategory(dto);

        if (newImage != null && !newImage.isEmpty()) {
            if (entity.getServiceImage() != null) {
                String oldPublicId = cloudinaryServiceImpl.extractPublicId(entity.getServiceImage());
                cloudinaryService.deleteFile(oldPublicId);
            }

            String newUrl = cloudinaryService.uploadFile(newImage, FOLDER);
            entity.setServiceImage(newUrl);
        }

        if (newPhotos != null && !newPhotos.isEmpty()) {
            if (entity.getPhotos() != null) {
                List<String> oldIds = entity.getPhotos().stream()
                        .map(cloudinaryServiceImpl::extractPublicId)
                        .filter(Objects::nonNull)
                        .toList();
                cloudinaryService.deleteFiles(oldIds);
            }

            List<String> newUrls = cloudinaryService.uploadFiles(newPhotos, FOLDER);
            entity.setPhotos(newUrls);
        }

        entity.setServiceName(dto.getServiceName());
        entity.setAboutService(dto.getAboutService());
        entity.setUseCases(dto.getUseCases());
        entity.setTraditionalSpecific(dto.getTraditionalSpecific());
        entity.setDroneSpecific(dto.getDroneSpecific());
        entity.setServiceCategory(resolvedCategory);
        entity.setCategory(resolvedCategory != null ? resolvedCategory.getName() : dto.getCategory());

        repository.save(entity);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Service updated successfully")
                .data(entity)
                .build();
    }

    private ServiceCategory resolveCategory(ServiceRequestDTO dto) {
        if (dto.getCategoryId() != null) {
            return categoryRepository.findById(dto.getCategoryId())
                    .orElseThrow(() -> new IllegalArgumentException("Selected service category not found"));
        }
        if (dto.getCategory() != null && !dto.getCategory().isBlank()) {
            return categoryRepository.findByNameIgnoreCase(dto.getCategory().trim()).orElse(null);
        }
        return null;
    }

    @Override
    public ApiResponseDto<?> deleteService(Long id) {
        ServiceEntity entity = repository.findById(id).orElse(null);
        if (entity == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Service not found")
                    .build();
        }

        entity.setActive(false);
        repository.save(entity);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Service deactivated successfully")
                .build();
    }

    @Override
    public ApiResponseDto<?> getAllServices() {
        List<ServiceEntity> list = repository.findByActiveTrue();
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Services fetched successfully")
                .data(list)
                .build();
    }

    @Override
    public ApiResponseDto<?> getServiceById(Long id) {
        return repository.findById(id)
                .<ApiResponseDto<?>>map(s -> ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message("Service found")
                        .data(s)
                        .build())
                .orElseGet(() -> ApiResponseDto.builder()
                        .success(false)
                        .statusCode(404)
                        .message("Service not found")
                        .build());
    }

    private String generateServiceId() {
        return generateServiceId(java.util.Set.of());
    }

    private String generateServiceId(java.util.Set<String> excludeIds) {
        long count = repository.count() + 1;
        String candidate;
        do {
            candidate = String.format("SRV%03d", count);
            count++;
        } while (repository.existsByServiceId(candidate) || excludeIds.contains(candidate));
        return candidate;
    }

    @Override
    public ApiResponseDto<?> searchServices(ServiceSearchRequest request) {
        Pageable pageable = buildPageable(request);
        Page<ServiceEntity> page = repository.findAll(ServiceSpecification.search(request), pageable);
        if (page.isEmpty()) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("No service found")
                    .data(null)
                    .build();
        }

        PageResponse<ServiceResponseDTO> response = PageResponse.<ServiceResponseDTO>builder()
                .content(page.getContent().stream()
                        .map(ServiceMapper::toResponse).toList())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Service Fetched successfully")
                .data(response)
                .build();
    }

    @Override
    public ByteArrayInputStream exportServices(ServiceSearchRequest request) {
        if (request.getExportType() == null) {
            throw new RuntimeException("Export type is required please select one (Excel,Pdf,Csv");
        }

        List<ServiceEntity> data;
        if (request.getServiceIds() != null && !request.getServiceIds().isEmpty()) {
            data = repository.findByServiceIdIn(request.getServiceIds());
        } else {
            data = repository.findAll(ServiceSpecification.search(request));
        }

        if (data.isEmpty()) {
            throw new RuntimeException("No service found to export");
        }

        log.info("Exporting {} services as {}", data.size(), request.getServiceIds());

        return fileService.export(
                data,
                request.getExportType(),
                "Vayuratha Private Limited",
                "Service Report",
                ServiceEntity.class
        );
    }

    @Override
    public ApiResponseDto<?> getServiceStats() {
        long totalServices = repository.count();
        long activeServices = repository.countByActiveTrue();
        long totalBookings = repository.count();
        long categories = repository.countByCategoryIsNotNull();

        java.util.Map<String, Long> stats = new java.util.HashMap<>();
        stats.put("totalServices", totalServices);
        stats.put("activeServices", activeServices);
        stats.put("totalBookings", totalBookings);
        stats.put("categories", categories);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Service stats fetched successfully")
                .data(stats)
                .build();
    }

    @Override
    public ApiResponseDto<?> getArchivedServices() {
        List<ServiceEntity> list = repository.findByActiveFalse();
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Archived services fetched successfully")
                .data(list)
                .build();
    }

    @Override
    public ApiResponseDto<?> restoreService(Long id) {
        ServiceEntity entity = repository.findById(id).orElse(null);
        if (entity == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Service not found")
                    .build();
        }

        entity.setActive(true);
        repository.save(entity);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Service restored successfully")
                .build();
    }

    @Override
    public ApiResponseDto<?> permanentlyDeleteService(Long id) {
        ServiceEntity entity = repository.findById(id).orElse(null);
        if (entity == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Service not found")
                    .build();
        }

        try {
            if (entity.getServiceImage() != null) {
                cloudinaryService.deleteFile(
                        cloudinaryServiceImpl.extractPublicId(entity.getServiceImage())
                );
            }

            if (entity.getPhotos() != null) {
                List<String> ids = entity.getPhotos()
                        .stream()
                        .map(cloudinaryServiceImpl::extractPublicId)
                        .filter(Objects::nonNull)
                        .toList();
                cloudinaryService.deleteFiles(ids);
            }

            repository.delete(entity);

            return ApiResponseDto.builder()
                    .success(true)
                    .statusCode(200)
                    .message("Service permanently deleted")
                    .build();

        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(409)
                    .message("Cannot delete — this service is still referenced in customer carts or orders")
                    .build();
        }
    }

    private Pageable buildPageable(ServiceSearchRequest request) {
        int page = Optional.ofNullable(request.getPage()).filter(p -> p >= 0).orElse(0);
        int size = Optional.ofNullable(request.getSize()).filter(s -> s > 0 && s <= 100).orElse(10);

        String sortBy = Optional
                .ofNullable(request.getSortBy())
                .filter(ALLOWED_SORT_FIELDS::contains)
                .orElse("createdAt");

        Sort.Direction direction;
        try {
            direction = Sort.Direction.fromString(
                    Optional.ofNullable(request.getSortDirection()).orElse("DESC"));
        } catch (Exception e) {
            direction = Sort.Direction.DESC;
        }

        return PageRequest.of(page, size, Sort.by(direction, sortBy));
    }

    @Override
    public ImportResult<ServiceEntity> importServices(MultipartFile file) {
        GenericImporter.RowMapper<ServiceEntity> mapper = new GenericImporter.RowMapper<>() {
            @Override
            public ServiceEntity mapExcelRow(Row row, int rowNum) throws Exception {
                return parseRow(rowNum,
                        getCellStr(row, 0),
                        getCellStr(row, 1),
                        getCellStr(row, 2),
                        getCellStr(row, 3),
                        getCellStr(row, 4),
                        getCellStr(row, 5)
                );
            }

            @Override
            public ServiceEntity mapCsvRow(String[] cols, int rowNum) throws Exception {
                return parseRow(rowNum,
                        getCol(cols, 0),
                        getCol(cols, 1),
                        getCol(cols, 2),
                        getCol(cols, 3),
                        getCol(cols, 4),
                        getCol(cols, 5)
                );
            }

            private String getCol(String[] cols, int i) {
                return i < cols.length ? cols[i].trim() : "";
            }
        };

        GenericImporter.DuplicateChecker<ServiceEntity> checker = (item, existing) -> {
            if (repository.existsByServiceName(item.getServiceName())) {
                return "Service name already exists in DB: " + item.getServiceName();
            }
            for (ServiceEntity e : existing) {
                if (e.getServiceName().equalsIgnoreCase(item.getServiceName())) {
                    return "Duplicate service name in file: " + item.getServiceName();
                }
            }
            return null;
        };

        ImportResult<ServiceEntity> result = fileService.importFile(file, mapper, checker);

        if (!result.getSuccessItems().isEmpty()) {
            java.util.Set<String> usedIds = new java.util.HashSet<>();
            List<ServiceEntity> withIds = result.getSuccessItems().stream()
                    .map(entity -> {
                        String newId = generateServiceId(usedIds);
                        usedIds.add(newId);
                        entity.setServiceId(newId);
                        return entity;
                    })
                    .toList();
            repository.saveAll(withIds);
            log.info("Imported {} services", result.getSuccessCount());
        }

        return result;
    }

    private ServiceEntity parseRow(int rowNum, String serviceName, String category,
                                   String aboutService, String useCases,
                                   String traditionalSpecific, String droneSpecific) {

        if (serviceName == null || serviceName.isBlank()) {
            throw new RuntimeException("Service Name is required");
        }
        if (aboutService == null || aboutService.isBlank()) {
            throw new RuntimeException("About Service is required");
        }

        ServiceCategory matchedCategory = (category != null && !category.isBlank())
                ? categoryRepository.findByNameIgnoreCase(category.trim()).orElse(null)
                : null;

        return ServiceEntity.builder()
                .serviceName(serviceName)
                .serviceCategory(matchedCategory)
                .category(matchedCategory != null ? matchedCategory.getName() : (category == null || category.isBlank() ? null : category))
                .aboutService(aboutService)
                .useCases(splitList(useCases))
                .traditionalSpecific(splitList(traditionalSpecific))
                .droneSpecific(splitList(droneSpecific))
                .serviceImage(DEFAULT_PLACEHOLDER_IMAGE)
                .active(true)
                .build();
    }

    private List<String> splitList(String value) {
        if (value == null || value.isBlank()) return List.of();
        return java.util.Arrays.stream(value.split("\\|"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String getCellStr(Row row, int col) {
        Cell cell = row.getCell(col, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null) return "";

        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf((long) cell.getNumericCellValue());
            default -> "";
        };
    }
}
