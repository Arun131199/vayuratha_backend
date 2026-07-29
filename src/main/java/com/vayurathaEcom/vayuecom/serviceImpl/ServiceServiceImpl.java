package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.ServiceRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.ServiceSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.PageResponse;
import com.vayurathaEcom.vayuecom.DTO.response.ServiceResponseDTO;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.enitity.ServiceEntity;
import com.vayurathaEcom.vayuecom.mapper.ServiceMapper;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.service.SerivceServices;
import com.vayurathaEcom.vayuecom.specification.ServiceSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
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

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "updatedAt",
            "serviceName", "serviceId"
    );

    @Override
    public ApiResponseDto<?> createService(ServiceRequestDTO dto, MultipartFile serviceImage, List<MultipartFile> photos) {
        String imageUrl = null;
        if (serviceImage != null &&!serviceImage.isEmpty()) {
            imageUrl =cloudinaryService.uploadFile(serviceImage,FOLDER);
        }

        List<String> photoUrls =cloudinaryService.uploadFiles(photos, FOLDER);

        String serviceId = generateServiceId();
        ServiceEntity entity = ServiceEntity.builder()
                .serviceId(serviceId)
                .serviceName(dto.getServiceName())
                .aboutService(dto.getAboutService())
                .useCases(dto.getUseCases())
                .traditionalSpecific(
                        dto.getTraditionalSpecific())
                .droneSpecific(dto.getDroneSpecific())
                .serviceImage(imageUrl)
                .photos(photoUrls)
                .build();

        ServiceEntity saved =repository.save(entity);
        log.info("Service created: {}",saved.getServiceId());

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("Service created successfully")
                .data(saved)
                .build();
    }

    @Override
    public ApiResponseDto<?> updateService(Long id, ServiceRequestDTO dto, MultipartFile newImage, List<MultipartFile> newPhotos) {
        ServiceEntity entity =repository.findById(id).orElse(null);
        if (entity == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Service not found")
                    .build();
        }

        if (newImage != null &&
                !newImage.isEmpty()) {
            if (entity.getServiceImage() != null) {
                String oldPublicId =
                        cloudinaryServiceImpl
                                .extractPublicId(
                                        entity.getServiceImage());
                cloudinaryService
                        .deleteFile(oldPublicId);
            }

            String newUrl = cloudinaryService
                    .uploadFile(newImage, FOLDER);
            entity.setServiceImage(newUrl);
        }

        if (newPhotos != null &&
                !newPhotos.isEmpty()) {
            if (entity.getPhotos() != null) {
                List<String> oldIds =
                        entity.getPhotos().stream()
                                .map(cloudinaryServiceImpl
                                        ::extractPublicId)
                                .filter(p -> p != null)
                                .toList();
                cloudinaryService
                        .deleteFiles(oldIds);
            }

            List<String> newUrls =
                    cloudinaryService
                            .uploadFiles(newPhotos, FOLDER);
            entity.setPhotos(newUrls);
        }

        entity.setServiceName(dto.getServiceName());
        entity.setAboutService(dto.getAboutService());
        entity.setUseCases(dto.getUseCases());
        entity.setTraditionalSpecific(
                dto.getTraditionalSpecific());
        entity.setDroneSpecific(
                dto.getDroneSpecific());

        repository.save(entity);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Service updated successfully")
                .data(entity)
                .build();
    }

    @Override
    public ApiResponseDto<?> deleteService(Long id) {
        ServiceEntity entity =repository.findById(id).orElse(null);
        if (entity == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Service not found")
                    .build();
        }

        if (entity.getServiceImage() != null) {
            cloudinaryService.deleteFile(
                    cloudinaryServiceImpl.extractPublicId(
                            entity.getServiceImage()));
        }

        if (entity.getPhotos() != null) {
            List<String> ids = entity.getPhotos()
                    .stream()
                    .map(cloudinaryServiceImpl
                            ::extractPublicId)
                    .filter(Objects::nonNull)
                    .toList();
            cloudinaryService.deleteFiles(ids);
        }

        repository.delete(entity);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Service deleted successfully")
                .build();
    }

    @Override
    public ApiResponseDto<?> getAllServices() {
        List<ServiceEntity> list =
                repository.findAll();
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
                .orElseGet(() ->
                        ApiResponseDto.builder()
                                .success(false)
                                .statusCode(404)
                                .message("Service not found")
                                .build());
    }

    private String generateServiceId() {
        long count = repository.count() + 1;
        return String.format("SRV%03d", count);
    }

    @Override
    public ApiResponseDto<?> searchServices(ServiceSearchRequest request) {
        Pageable pageable=buildPageable(request);
        Page<ServiceEntity> page=repository.findAll(ServiceSpecification.search(request),pageable);
        if(page.isEmpty()){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("No service found")
                    .data(null)
                    .build();
        }

        PageResponse<ServiceResponseDTO> response=PageResponse.<ServiceResponseDTO>builder().
                content(page.getContent().stream()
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
        if(request.getExportType()==null){
            throw new RuntimeException("Export type is required please select one (Excel,Pdf,Csv");
        }

        List<ServiceEntity> data;
        if(request.getServiceIds()!=null && !request.getServiceIds().isEmpty()){
            data=repository.findByServiceIdIn(request.getServiceIds());
        }else {
            data=repository.findAll(ServiceSpecification.search(request));
        }

        if(data.isEmpty()){
            throw new RuntimeException("No service found to export");
        }

        log.info("Exporting {} services as {}",data.size(),request.getServiceIds());

        return fileService.export(
                data,
                request.getExportType(),
                "Vayuratha Private Limited",
                "Service Report",
                ServiceEntity.class
        );
    }



    private Pageable buildPageable(
            ServiceSearchRequest request) {

        int page = Optional
                .ofNullable(request.getPage())
                .filter(p -> p >= 0).orElse(0);

        int size = Optional
                .ofNullable(request.getSize())
                .filter(s -> s > 0 && s <= 100)
                .orElse(10);

        String sortBy = Optional
                .ofNullable(request.getSortBy())
                .filter(ALLOWED_SORT_FIELDS::contains)
                .orElse("createdAt");

        Sort.Direction direction;
        try {
            direction = Sort.Direction.fromString(
                    Optional.ofNullable(
                                    request.getSortDirection())
                            .orElse("DESC"));
        } catch (Exception e) {
            direction = Sort.Direction.DESC;
        }

        return PageRequest.of(page,size,Sort.by(direction,sortBy));
    }
}
