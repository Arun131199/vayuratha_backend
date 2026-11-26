package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.mobiletest.MobileTestReviewService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/mobile-tests")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class AdminMobileTestReviewController {

    private final MobileTestReviewService reviewService;

    @GetMapping("/attempts/{attemptId}/review")
    public ResponseEntity<ApiResponseDto<?>> review(@PathVariable Long attemptId) {
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponseDto.builder()
                .success(true)
                .statusCode(HttpStatus.OK.value())
                .message("Attempt review fetched")
                .data(reviewService.review(attemptId))
                .build());
    }
}