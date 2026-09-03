package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.ServiceRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.ServiceSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.service.SerivceServices;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/services")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class ServiceController {

    private final SerivceServices serivceServices;
    private final ObjectMapper objectMapper;
    private final FileExportImportService fileService;

    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;   // 5MB
    private static final long MAX_VIDEO_SIZE = 50L * 1024 * 1024;  // 50MB
    private static final int MAX_PHOTOS_COUNT = 10;

    private static final List<String>
            ALLOWED_IMAGE_TYPES = List.of(
            "image/jpeg", "image/jpg",
            "image/png",  "image/webp"
    );
    private static final List<String>
            ALLOWED_VIDEO_TYPES = List.of(
            "video/mp4", "video/avi",
            "video/mov", "video/mkv"
    );


    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> create(
            @RequestPart("data") String dataJson,
            @RequestPart(value = "serviceImage", required = false)
            MultipartFile serviceImage,
            @RequestPart(value = "photos", required = false)
            List<MultipartFile> photos
    ) {

        ServiceRequestDTO dto =parseDto(dataJson);
        if (serviceImage != null &&!serviceImage.isEmpty()) {
            ResponseEntity<ApiResponseDto<?>> err =validateImage(serviceImage,"Service image");
            if (err != null) return err;
        }
        if (photos != null && !photos.isEmpty()) {
            ResponseEntity<ApiResponseDto<?>> err = validatePhotos(photos);
            if (err != null) return err;
        }

       log.info("Creating service: {}",dto.getServiceName());
        return ResponseEntity.status(HttpStatus.CREATED).body(serivceServices.createService(dto, serviceImage, photos));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAllServices() {
        return ResponseEntity.status(HttpStatus.OK).body(serivceServices.getAllServices());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getById(@PathVariable Long id) {
        if (id == null || id <= 0) {
            return badRequest(
                    "Invalid service ID");
        }
        return ResponseEntity.status(HttpStatus.OK).body(serivceServices.getServiceById(id));
    }

    @PostMapping(value = "/import", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> importFile(@RequestParam("file") MultipartFile file) {
        com.vayurathaEcom.vayuecom.component.imports.ImportResult<com.vayurathaEcom.vayuecom.enitity.ServiceEntity> result =
                serivceServices.importServices(file);

        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message(String.format(
                                "Import done. Success: %d, Failed: %d",
                                result.getSuccessCount(),
                                result.getFailedCount()))
                        .data(result)
                        .build());
    }

    @GetMapping("/import/download-template")
    public ResponseEntity<byte[]> downloadTemplate(@RequestParam(defaultValue = "csv") String type) {
        String header = "ServiceName,Category,AboutService,UseCases,TraditionalSpecific,DroneSpecific\n";
        String sample = "Crop Spraying,Agriculture,\"Aerial crop spraying service\",\"Large farms|Small farms\",\"Manual labor|Tractor spraying\",\"Faster|Precise|Autonomous\"\n";

        byte[] content = (header + sample).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String filename = "service_import_template.csv";
        String contentType = "text/csv";

        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
                .contentType(org.springframework.http.MediaType.parseMediaType(contentType))
                .body(content);
    }

    @PutMapping(
            value = "/{id}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ApiResponseDto<?>> update(
            @PathVariable Long id,
            @RequestPart("data") String dataJson,
            @RequestPart(value = "serviceImage",
                    required = false)
            MultipartFile serviceImage,
            @RequestPart(value = "photos",
                    required = false)
            List<MultipartFile> photos
    ) {
        ServiceRequestDTO dto = parseDto(dataJson);
        if (serviceImage != null &&
                !serviceImage.isEmpty()) {
            ResponseEntity<ApiResponseDto<?>> err =
                    validateImage(serviceImage,
                            "Service image");
            if (err != null) return err;
        }

        if (photos != null && !photos.isEmpty()) {
            ResponseEntity<ApiResponseDto<?>> err =
                    validatePhotos(photos);
            if (err != null) return err;
        }

        log.info("Updating service ID: {}", id);

        return ResponseEntity.ok(
                serivceServices.updateService(
                        id, dto, serviceImage, photos));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> delete(@PathVariable Long id) {
        if (id == null || id <= 0) {
            return badRequest(
                    "Invalid service ID");
        }
        log.info("Deleting service ID: {}", id);
        return ResponseEntity.ok(serivceServices.deleteService(id));
    }

    @PostMapping("/search")
    public ResponseEntity<ApiResponseDto<?>> search(@RequestBody ServiceSearchRequest request){
        return ResponseEntity.ok(serivceServices.searchServices(request));
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestBody ServiceSearchRequest request
    ){
        if(request.getExportType()==null){
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .build();
        }

        ByteArrayInputStream data=serivceServices.exportServices(request);
        HttpHeaders headers=new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=" +fileService.getFilename(
                                request.getExportType(),
                                "services_report")
        );

        headers.add(HttpHeaders.CONTENT_TYPE,fileService.getContentType(request.getExportType()));
        headers.add(HttpHeaders.CACHE_CONTROL,"no-cache, no-store, must-revalidate");

        try{
            return ResponseEntity.ok().headers(headers).body(data.readAllBytes());
        }catch (Exception e){
            throw new RuntimeException("Failed to export services"+e.getMessage());
        }
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponseDto<?>> getStats() {
        return ResponseEntity.status(HttpStatus.OK).body(serivceServices.getServiceStats());
    }

    @GetMapping("/archived")
    public ResponseEntity<ApiResponseDto<?>> getArchived() {
        return ResponseEntity.status(HttpStatus.OK).body(serivceServices.getArchivedServices());
    }

    @PatchMapping("/{id}/restore")
    public ResponseEntity<ApiResponseDto<?>> restore(@PathVariable Long id) {
        ApiResponseDto<?> response = serivceServices.restoreService(id);
        HttpStatus status = HttpStatus.resolve(response.getStatusCode());
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<ApiResponseDto<?>> permanentDelete(@PathVariable Long id) {
        ApiResponseDto<?> response = serivceServices.permanentlyDeleteService(id);
        HttpStatus status = HttpStatus.resolve(response.getStatusCode());
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    private ServiceRequestDTO parseDto(String dataJson) {
        try {
            return objectMapper.readValue(
                    dataJson, ServiceRequestDTO.class);
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "Invalid request data format. " +
                            "Please check your JSON: " +
                            e.getMessage());
        }
    }

    private ResponseEntity<ApiResponseDto<?>> badRequest(String message) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponseDto.builder()
                        .success(false)
                        .statusCode(400)
                        .message(message)
                        .data(null)
                        .build());
    }

    private ResponseEntity<ApiResponseDto<?>>validateImage(MultipartFile file,String fieldName) {
        String contentType = file.getContentType();
        if (contentType == null ||
                !ALLOWED_IMAGE_TYPES
                        .contains(contentType)) {
            return badRequest(
                    fieldName + " must be an image " +
                            "(jpg, png, webp). " +
                            "Received: " + contentType);
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            long sizeInMb =
                    file.getSize() / (1024 * 1024);
            return badRequest(
                    fieldName + " size " + sizeInMb +
                            "MB exceeds the 5MB limit. " +
                            "Please compress and try again");
        }

        return null;
    }

    private ResponseEntity<ApiResponseDto<?>>validatePhotos(List<MultipartFile> photos) {

        if (photos.size() > MAX_PHOTOS_COUNT) {
            return badRequest("Maximum " + MAX_PHOTOS_COUNT +
                            " files allowed. " +
                            "You uploaded: " + photos.size()
            );
        }

        List<String> errors = new ArrayList<>();

        for (int i = 0; i < photos.size(); i++) {
            MultipartFile file = photos.get(i);
            String name = file.getOriginalFilename();
            String contentType = file.getContentType();
            if (file.isEmpty()) {
                errors.add("File " + (i + 1) + " (" + name + ") is empty");
                continue;
            }

            boolean isImage = contentType != null &&
                    ALLOWED_IMAGE_TYPES.contains(contentType);
            boolean isVideo = contentType != null &&
                    ALLOWED_VIDEO_TYPES.contains(contentType);

            if (!isImage && !isVideo) {
                errors.add(
                        "File " + (i + 1) +
                                " (" + name + "): " +
                                "Invalid type '" +
                                contentType + "'. " +
                                "Allowed: jpg, png, " +
                                "webp, mp4, avi, mov");
                continue;
            }

            if (isImage &&
                    file.getSize() > MAX_IMAGE_SIZE) {
                long mb =
                        file.getSize() / (1024 * 1024);
                errors.add(
                        "Image " + (i + 1) +
                                " (" + name + "): " +
                                mb + "MB exceeds 5MB limit");
            }

            if (isVideo &&
                    file.getSize() > MAX_VIDEO_SIZE) {
                long mb =
                        file.getSize() / (1024 * 1024);
                errors.add(
                        "Video " + (i + 1) +
                                " (" + name + "): " +
                                mb + "MB exceeds 50MB limit");
            }
        }

        if (!errors.isEmpty()) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("File validation failed")
                            .data(errors)
                            .build());
        }

        return null;
    }


}
