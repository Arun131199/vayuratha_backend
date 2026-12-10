package com.vayurathaEcom.vayuecom.controller.coupons;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.mobiletest.ScoreCouponServiceImpl;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/coupons")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class AdminCouponController {
    private final ScoreCouponServiceImpl couponService;

    @GetMapping("/admin/usage")
    public ResponseEntity<ApiResponseDto<?>> getCouponUsageStats() {
        var stats = couponService.getCouponUsageStats();
        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .statusCode(200)
                        .success(true)
                        .message("Coupon usage stats")
                        .data(stats)
                        .build()
        );
    }
}
