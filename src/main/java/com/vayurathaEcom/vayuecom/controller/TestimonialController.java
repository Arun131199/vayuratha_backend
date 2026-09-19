package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.TestimonialRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.TestimonialService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/testimonials")
@RequiredArgsConstructor
public class TestimonialController {

    private final TestimonialService testimonialService;

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll() {
        return ResponseEntity.ok(testimonialService.getAll());
    }

    @GetMapping("/visible")
    public ResponseEntity<ApiResponseDto<?>> getVisible() {
        return ResponseEntity.ok(testimonialService.getVisible());
    }

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> create(@Valid @RequestBody TestimonialRequest request) {
        ApiResponseDto<?> response = testimonialService.create(request);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> update(@PathVariable Long id, @Valid @RequestBody TestimonialRequest request) {
        ApiResponseDto<?> response = testimonialService.update(id, request);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PatchMapping("/{id}/visibility")
    public ResponseEntity<ApiResponseDto<?>> toggleVisibility(@PathVariable Long id) {
        ApiResponseDto<?> response = testimonialService.toggleVisibility(id);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> delete(@PathVariable Long id) {
        ApiResponseDto<?> response = testimonialService.delete(id);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PostMapping("/import-google")
    public ResponseEntity<ApiResponseDto<?>> importFromGoogle() {
        ApiResponseDto<?> response = testimonialService.importFromGoogle();
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }
}