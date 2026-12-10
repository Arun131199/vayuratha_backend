package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.CourseBatchRequests;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.course.CourseBatchService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// Admin dashboard: course batches (slots)
@RestController
@RequestMapping("/api/admin/course-batches")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class CourseBatchController {

    private final CourseBatchService service;

    // GET /api/admin/course-batches            -> all courses
    // GET /api/admin/course-batches?courseId=5 -> one course
    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getBatches(@RequestParam(required = false) Long courseId) {
        ApiResponseDto<?> res = service.getBatches(courseId);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @GetMapping("/unassigned")
    public ResponseEntity<ApiResponseDto<?>> getUnassignedStudents(@RequestParam Long courseId) {
        ApiResponseDto<?> res = service.getUnassignedStudents(courseId);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @GetMapping("/students/search")
    public ResponseEntity<ApiResponseDto<?>> searchAssignableStudents(
            @RequestParam Long courseId,
            @RequestParam(defaultValue = "") String q) {
        ApiResponseDto<?> res = service.searchAssignableStudents(courseId, q);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getBatchDetail(@PathVariable Long id) {
        ApiResponseDto<?> res = service.getBatchDetail(id);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PostMapping("/generate")
    public ResponseEntity<ApiResponseDto<?>> generateBatches(
            @RequestBody @Valid CourseBatchRequests.GenerateBatches request) {
        ApiResponseDto<?> res = service.generateBatches(request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> createBatch(
            @RequestBody @Valid CourseBatchRequests.CreateBatch request) {
        ApiResponseDto<?> res = service.createBatch(request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PatchMapping("/{id}/seats")
    public ResponseEntity<ApiResponseDto<?>> updateSeats(
            @PathVariable Long id,
            @RequestBody @Valid CourseBatchRequests.UpdateSeats request) {
        ApiResponseDto<?> res = service.updateSeats(id, request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PatchMapping("/{id}/assign")
    public ResponseEntity<ApiResponseDto<?>> assignStudent(
            @PathVariable Long id,
            @RequestBody @Valid CourseBatchRequests.AssignStudent request) {
        ApiResponseDto<?> res = service.assignStudent(id, request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PatchMapping("/{id}/remove")
    public ResponseEntity<ApiResponseDto<?>> removeStudent(
            @PathVariable Long id,
            @RequestBody @Valid CourseBatchRequests.AssignStudent request) {
        ApiResponseDto<?> res = service.removeStudent(id, request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> deleteBatch(@PathVariable Long id) {
        ApiResponseDto<?> res = service.deleteBatch(id);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }
}