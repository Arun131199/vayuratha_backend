package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.CourseEnrollmentRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.CourseRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.UpdateProgressRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.CourseService;
import com.vayurathaEcom.vayuecom.serviceImpl.CourseServiceImpl;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@RestController
@RequestMapping("api/v1/courses")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class CourseController {
    private final CourseService courseService;
    private final ObjectMapper objectMapper;

    // POST /api/courses
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>>
    create(
            @RequestPart("data") String dataJson,
            @RequestPart(value = "courseImage",
                    required = false)
            MultipartFile courseImage,
            @RequestPart(value = "media",
                    required = false)
            List<MultipartFile> media
    ) {

        CourseRequestDTO dto = parseDto(dataJson, CourseRequestDTO.class);
        return ResponseEntity.status(HttpStatus.CREATED).body(courseService.createCourse(dto, courseImage, media));
    }

    @PutMapping(value = "/{id}",
            consumes = MediaType
                    .MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ApiResponseDto<?>> update(
            @PathVariable Long id,
            @RequestPart("data") String dataJson,
            @RequestPart(value = "courseImage",
                    required = false)
            MultipartFile courseImage,
            @RequestPart(value = "media",
                    required = false)
            List<MultipartFile> media
    ) {

        CourseRequestDTO dto = parseDto(
                dataJson, CourseRequestDTO.class);
        return ResponseEntity.ok(courseService.updateCourse(id, dto, courseImage, media));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(courseService.deleteCourse(id));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll(@RequestParam(required = false) Long userId) {
        return ResponseEntity.ok(courseService.getAllCourses(userId));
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
    public ResponseEntity<ApiResponseDto<?>>
    enroll(@Valid @RequestBody CourseEnrollmentRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(courseService.enroll(dto));
    }

    @GetMapping("/enrollments")
    public ResponseEntity<ApiResponseDto<?>>
    getAllEnrollments() {return ResponseEntity.ok(courseService.getAllEnrollments());
    }

    @GetMapping("/enrollments/{id}")
    public ResponseEntity<ApiResponseDto<?>>
    getEnrollmentById(@PathVariable Long id) {
        return ResponseEntity.ok(courseService.getEnrollmentById(id));
    }

    @GetMapping("/enrollments/user/{userId}")
    public ResponseEntity<ApiResponseDto<?>>
    getUserEnrollments(@PathVariable Long userId) {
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

    private <T> T parseDto(String json, Class<T> clazz) {
        try {
            return objectMapper
                    .readValue(json, clazz);
        } catch (Exception e) {
            throw new RuntimeException(
                    "Invalid JSON: " +
                            e.getMessage());
        }
    }
}
