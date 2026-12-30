package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.service.course.CourseService;
import com.vayurathaEcom.vayuecom.serviceImpl.CourseCategoryServiceImpl;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.util.List;

@RestController
@RequestMapping("api/v1/courses")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class CourseController {
    private final CourseService courseService;
    private final ObjectMapper objectMapper;
    private final com.vayurathaEcom.vayuecom.component.FileExportImportService fileService;
    private final CourseCategoryServiceImpl courseCategoryService;


    // POST /api/courses
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> create(
            @RequestPart("data") String dataJson,
            @RequestPart(value = "courseImage", required = false) MultipartFile courseImage,
            @RequestPart(value = "media", required = false) List<MultipartFile> media
    ) {
        CourseRequestDTO dto = parseDto(dataJson, CourseRequestDTO.class);
        ApiResponseDto<?> response = courseService.createCourse(dto, courseImage, media);
        HttpStatus status = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> update(
            @PathVariable Long id,
            @RequestPart("data") String dataJson,
            @RequestPart(value = "courseImage", required = false) MultipartFile courseImage,
            @RequestPart(value = "media", required = false) List<MultipartFile> media
    ) {
        CourseRequestDTO dto = parseDto(dataJson, CourseRequestDTO.class);
        ApiResponseDto<?> response = courseService.updateCourse(id, dto, courseImage, media);
        HttpStatus status = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(courseService.deleteCourse(id));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll(@RequestParam(required = false) Long userId,
                                                    // off for older apps: they would sell a combo as a single course
                                                    @RequestParam(defaultValue = "false") boolean combos) {
        return ResponseEntity.ok(courseService.getAllCourses(userId, combos));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getById(
            @PathVariable Long id,
            @RequestParam(required = false)
            Long userId
    ) {
        return ResponseEntity.ok(courseService.getCourseById(id, userId));
    }

    @PostMapping("/enroll")
    public ResponseEntity<ApiResponseDto<?>> enroll(@Valid @RequestBody CourseEnrollmentRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(courseService.enroll(dto));
    }

    @GetMapping("/enrollments")
    public ResponseEntity<ApiResponseDto<?>> getAllEnrollments() {
        return ResponseEntity.ok(courseService.getAllEnrollments());
    }

    @GetMapping("/enrollments/archived")
    public ResponseEntity<ApiResponseDto<?>> getArchivedEnrollments() {
        return ResponseEntity.ok(courseService.getArchivedEnrollments());
    }

    @GetMapping("/enrollments/{id}")
    public ResponseEntity<ApiResponseDto<?>> getEnrollmentById(@PathVariable Long id) {
        return ResponseEntity.ok(courseService.getEnrollmentById(id));
    }

    @GetMapping("/enrollments/user/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getUserEnrollments(@PathVariable Long userId) {
        return ResponseEntity.ok(courseService.getUserEnrollments(userId));
    }

    @PatchMapping("/progress/{userId}/{courseId}")
    public ResponseEntity<ApiResponseDto<?>> updateProgress(
            @PathVariable Long userId,
            @PathVariable Long courseId,
            @Valid @RequestBody
            UpdateProgressRequest request
    ) {
        return ResponseEntity.ok(courseService.updateProgress(userId, courseId, request));
    }

    @GetMapping("/certificates/{userId}")
    public ResponseEntity<ApiResponseDto<?>>
    getCertificates(@PathVariable Long userId) {
        return ResponseEntity.ok(courseService.getUserCertificates(userId));
    }

    @GetMapping("/summary/{userId}")
    public ResponseEntity<ApiResponseDto<?>>
    getSummary(@PathVariable Long userId) {

        return ResponseEntity.ok(courseService.getUserCourseSummary(userId));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponseDto<?>> getStats() {
        return ResponseEntity.ok(courseService.getCourseStats());
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> importFile(@RequestParam("file") MultipartFile file) {
        com.vayurathaEcom.vayuecom.component.imports.ImportResult<CoursesEntity> result =
                courseService.importCourses(file);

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

    @GetMapping("/archived")
    public ResponseEntity<ApiResponseDto<?>> getArchived() {
        return ResponseEntity.ok(courseService.getArchivedCourses());
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponseDto<?>> updateStatus(
            @PathVariable Long id,
            @RequestBody java.util.Map<String, String> body
    ) {
        String statusStr = body.get("status");
        com.vayurathaEcom.vayuecom.enums.CourseStatus status;
        try {
            status = com.vayurathaEcom.vayuecom.enums.CourseStatus.valueOf(statusStr);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(
                    ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("Invalid status value: " + statusStr)
                            .build());
        }
        ApiResponseDto<?> response = courseService.updateCourseStatus(id, status);
        HttpStatus resolved = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(resolved != null ? resolved : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @PatchMapping("/{id}/archive")
    public ResponseEntity<ApiResponseDto<?>> archive(@PathVariable Long id) {
        ApiResponseDto<?> response = courseService.archiveCourse(id);
        HttpStatus status = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @PatchMapping("/{id}/restore")
    public ResponseEntity<ApiResponseDto<?>> restore(@PathVariable Long id) {
        ApiResponseDto<?> response = courseService.restoreCourse(id);
        HttpStatus status = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @GetMapping("/import/download-template")
    public ResponseEntity<byte[]> downloadTemplate() {
        String header = "CourseName,CourseCode,Description,Price,Category,Duration,Highlights,LearnContent\n";
        String sample = "Drone Pilot Basics,CRS-PILOT-01,\"Learn to fly drones safely and confidently\",4999,Pilot Training,4 Weeks,\"Hands-on flying|Certification|Job assistance\",\"Basic controls|Safety rules|Weather awareness\"\n";

        byte[] content = (header + sample).getBytes(java.nio.charset.StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=course_import_template.csv")
                .contentType(org.springframework.http.MediaType.parseMediaType("text/csv"))
                .body(content);
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> export(@RequestBody com.vayurathaEcom.vayuecom.DTO.request.CourseSearchRequest request) {
        if (request.getExportType() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }

        ByteArrayInputStream data = courseService.exportCourses(request);

        String filename = "courses_report." + switch (request.getExportType()) {
            case EXCEL -> "xlsx";
            case PDF -> "pdf";
            case CSV -> "csv";
        };

        String contentType = switch (request.getExportType()) {
            case EXCEL -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case PDF -> "application/pdf";
            case CSV -> "text/csv";
        };

        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.add(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);
        headers.add(org.springframework.http.HttpHeaders.CONTENT_TYPE, contentType);
        headers.add(org.springframework.http.HttpHeaders.CACHE_CONTROL, "no-cache, no-store, must-revalidate");

        try {
            return ResponseEntity.ok().headers(headers).body(data.readAllBytes());
        } catch (Exception e) {
            throw new RuntimeException("Courses could not be exported. Please try again", e);
        }
    }

    @PatchMapping("/enrollments/{id}/status")
    public ResponseEntity<ApiResponseDto<?>> updateEnrollmentStatus(
            @PathVariable Long id,
            @RequestBody java.util.Map<String, String> body) {
        com.vayurathaEcom.vayuecom.enums.EnrollmentStatus status =
                com.vayurathaEcom.vayuecom.util.EnumParams.require(
                        com.vayurathaEcom.vayuecom.enums.EnrollmentStatus.class, body.get("status"), "status");
        String remarks = body.get("remarks");
        return ResponseEntity.ok(courseService.updateEnrollmentStatus(id, status, remarks));
    }

    @GetMapping("/enrollments/export")
    public ResponseEntity<byte[]> exportEnrollments(
            @RequestParam com.vayurathaEcom.vayuecom.enums.ExportType exportType) {
        var data = courseService.exportEnrollments(exportType);
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=" + fileService.getFilename(exportType, "course_enrollments"));
        headers.add(HttpHeaders.CONTENT_TYPE, fileService.getContentType(exportType));
        try {
            return ResponseEntity.ok().headers(headers).body(data.readAllBytes());
        } catch (Exception e) {
            throw new RuntimeException("Export failed");
        }
    }

    @PutMapping(
            value = "/reorder",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ApiResponseDto<?>> reorderCourses(@RequestBody CourseReorderRequest request) {
        ApiResponseDto<?> response = courseService.reorderCourses(request);
        HttpStatus status = HttpStatus.resolve(response.getStatusCode());
        return ResponseEntity
                .status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR)
                .body(response);
    }

    @PostMapping(value = "/categories", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> createCategory(
            @RequestPart("data") String dataJson,
            @RequestPart(value = "icon", required = false) MultipartFile icon
    ) {
        CourseCategoryRequestDTO dto = parseDto(dataJson, CourseCategoryRequestDTO.class);
        ApiResponseDto<?> res = courseCategoryService.createCategory(dto, icon);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PutMapping(value = "/categories/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> updateCategory(
            @PathVariable Long id,
            @RequestPart("data") String dataJson,
            @RequestPart(value = "icon", required = false) MultipartFile icon
    ) {
        CourseCategoryRequestDTO dto = parseDto(dataJson, CourseCategoryRequestDTO.class);
        ApiResponseDto<?> res = courseCategoryService.updateCategory(id, dto, icon);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PutMapping(value = "/categories/reorder", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponseDto<?>> reorderCategories(
            @RequestBody com.vayurathaEcom.vayuecom.DTO.request.CategoryReorderRequest request
    ) {
        ApiResponseDto<?> res = courseCategoryService.reorderCategories(request.getCategoryIds());
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<ApiResponseDto<?>> deleteCategory(@PathVariable Long id) {
        ApiResponseDto<?> res = courseCategoryService.deleteCategory(id);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @GetMapping("/categories")
    public ResponseEntity<ApiResponseDto<?>> getAllCategories(
            @RequestParam(defaultValue = "false") boolean includeCourses,
            @RequestParam(required = false) Long userId
    ) {
        return ResponseEntity.ok(courseCategoryService.getAllCategories(includeCourses, userId));
    }

    @GetMapping("/categories/{id}")
    public ResponseEntity<ApiResponseDto<?>> getCategoryById(
            @PathVariable Long id,
            @RequestParam(required = false) Long userId
    ) {
        ApiResponseDto<?> res = courseCategoryService.getCategoryById(id, userId);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @GetMapping("/categories/{categoryId}/courses")
    public ResponseEntity<ApiResponseDto<?>> getCoursesByCategory(
            @PathVariable Long categoryId,
            @RequestParam(required = false) Long userId
    ) {
        ApiResponseDto<?> res = courseCategoryService.getCoursesByCategory(categoryId, userId);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }


    private <T> T parseDto(String json, Class<T> clazz) {
        try {
            return objectMapper
                    .readValue(json, clazz);
        } catch (Exception e) {
            throw new RuntimeException("Some details are not valid. Please check the form and try again", e);
        }
    }
}