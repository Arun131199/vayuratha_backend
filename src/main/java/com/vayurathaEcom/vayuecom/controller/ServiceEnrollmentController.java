package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.ServiceEnrollmentRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.ServiceEnrollmentSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.request.UpdateServiceEnrollmentStatusRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.service.ServiceEnrollService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;

@RestController
@RequestMapping("/api/v1/service-enrollments")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class ServiceEnrollmentController {
    private final ServiceEnrollService service;
    private final FileExportImportService fileService;

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> enroll(@Valid @RequestBody ServiceEnrollmentRequestDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.enroll(dto));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getById(@PathVariable Long id) {

        if (id <= 0) {
            return ResponseEntity
                    .badRequest()
                    .body(ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("Invalid ID")
                            .build());
        }

        return ResponseEntity.ok(service.getById(id));
    }

    @PostMapping("/search")
    public ResponseEntity<ApiResponseDto<?>>
    search(@RequestBody ServiceEnrollmentSearchRequest request) {
        return ResponseEntity.ok(service.search(request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponseDto<?>>updateStatus(
            @PathVariable Long id, @Valid @RequestBody UpdateServiceEnrollmentStatusRequest request
    ) {
        if (id <= 0) {
            return ResponseEntity
                    .badRequest()
                    .body(ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("Invalid ID")
                            .build());
        }

        return ResponseEntity.ok(
                service.updateStatus(id, request));
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> export(@RequestBody ServiceEnrollmentSearchRequest request) {

        if (request.getExportType() == null) {
            return ResponseEntity
                    .badRequest().build();
        }

        ByteArrayInputStream data =service.export(request);

        HttpHeaders headers = new HttpHeaders();
        headers.add(
                HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=" +
                        fileService.getFilename(
                                request.getExportType(),
                                "service_enrollments"));
        headers.add(
                HttpHeaders.CONTENT_TYPE,
                fileService.getContentType(
                        request.getExportType()));
        headers.add(
                HttpHeaders.CACHE_CONTROL,
                "no-cache, no-store, must-revalidate");

        try {
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(data.readAllBytes());
        } catch (Exception e) {
            throw new RuntimeException(
                    "Export failed: " + e.getMessage());
        }
    }

    @PostMapping(
            value = "/import",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ApiResponseDto<?>> importFile(
            @RequestParam("file")
            MultipartFile file) {

        String filename =file.getOriginalFilename();

        if (filename == null ||
                (!filename.endsWith(".xlsx") &&
                        !filename.endsWith(".xls") &&
                        !filename.endsWith(".csv"))) {
            return ResponseEntity
                    .badRequest()
                    .body(ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("Only .xlsx, .xls, " +
                                    ".csv files allowed")
                            .build());
        }

        ImportResult<ServiceEnrollment> result =service.importFile(file);
        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message(String.format(
                                "Import completed — " +
                                        "Success: %d, Failed: %d, " +
                                        "Skipped: %d",
                                result.getSuccessCount(),
                                result.getFailedCount(),
                                result.getSkippedCount()))
                        .data(result)
                        .build());
    }

    @GetMapping("/import/template")
    public ResponseEntity<byte[]> downloadTemplate(@RequestParam(defaultValue = "csv") String type) {

        String header = "Full Name,Service Name,Email," +"Mobile,Booking Date,Slot Time," +"Address,Additional Notes\n";
        String sample ="John Doe,Agricultural Spray," +"john@example.com,9876543210," +"2024-06-15,10:00 AM," +"123 Main St Chennai," +"Please call before visit\n";

        byte[] content =(header + sample).getBytes();
        String filename ="service_enrollment_template.csv";
        String contentType = "text/csv";

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=" + filename);
        headers.add(HttpHeaders.CONTENT_TYPE,contentType);

        return ResponseEntity.ok().headers(headers).body(content);
    }


}
