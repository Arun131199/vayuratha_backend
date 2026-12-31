package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.CourseBatchRequests;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.course.CourseBatchService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/courses")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class CourseSlotController {

    private final CourseBatchService service;

    @GetMapping("/{courseId}/slots")
    public ResponseEntity<ApiResponseDto<?>> getAvailableSlots(@PathVariable Long courseId) {
        ApiResponseDto<?> res = service.getAvailableSlots(courseId);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @GetMapping("/add-ons")
    public ResponseEntity<ApiResponseDto<?>> getAddOns(@RequestParam(required = false) Long courseId) {
        ApiResponseDto<?> res = service.getAddOns(courseId);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PostMapping("/enrollments/{enrollmentId}/slot")
    public ResponseEntity<ApiResponseDto<?>> selectSlot(
            @PathVariable String enrollmentId,
            @RequestBody @Valid CourseBatchRequests.SelectSlot request) {
        ApiResponseDto<?> res = service.reserveSlot(enrollmentId, request.getSlotId());
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PostMapping("/enrollments/{enrollmentId}/payment/create")
    public ResponseEntity<ApiResponseDto<?>> createPaymentOrder(
            @PathVariable String enrollmentId,
            @RequestParam(defaultValue = "FULL") String option,
            @RequestParam(required = false) String couponCode,
            @RequestParam(required = false) Long addOnSlotId,
            @RequestParam(required = false) Long comboId,
            @RequestBody(required = false) java.util.Map<String, Object> body
    ) {
        String resolvedCoupon = couponCode;
        if ((resolvedCoupon == null || resolvedCoupon.isBlank())
                && body != null
                && body.get("couponCode") != null) {
            resolvedCoupon = String.valueOf(body.get("couponCode"));
        }
        ApiResponseDto<?> response = service.createPaymentOrder(enrollmentId, option, resolvedCoupon, addOnSlotId, comboId);
        HttpStatus status = HttpStatus.resolve(
                response.getStatusCode() != null ? response.getStatusCode() : 200
        );
        return ResponseEntity
                .status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR)
                .body(response);
    }

    @PatchMapping("/enrollments/{id}/balance-received")
    public ResponseEntity<ApiResponseDto<?>> balanceReceived(@PathVariable Long id) {
        ApiResponseDto<?> res = service.balanceReceived(id);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PostMapping("/payment/verify")
    public ResponseEntity<ApiResponseDto<?>> verifyPayment(
            @RequestBody @Valid CourseBatchRequests.VerifyPayment request) {
        ApiResponseDto<?> res = service.verifyPayment(request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }
}