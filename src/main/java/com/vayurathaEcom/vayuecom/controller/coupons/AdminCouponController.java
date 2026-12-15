package com.vayurathaEcom.vayuecom.controller.coupons;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.mobiletest.ScoreCouponServiceImpl;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/coupons")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class AdminCouponController {
    private final ScoreCouponServiceImpl couponService;

    @GetMapping("/admin/usage")
    public ResponseEntity<ApiResponseDto<?>> getCouponUsageStats(
            @RequestParam(defaultValue = "false") boolean archived) {
        var stats = couponService.getCouponUsageStats(archived);
        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .statusCode(200)
                        .success(true)
                        .message("Coupon usage stats")
                        .data(stats)
                        .build()
        );
    }

    /** Hides coupon codes from the usage report. Body: { "codes": ["Vayuratha25", ...] } */
    @PatchMapping("/admin/usage/archive")
    public ResponseEntity<ApiResponseDto<?>> archiveCoupons(
            @RequestBody Map<String, List<String>> body,
            Authentication authentication) {
        int archived = couponService.archiveCouponCodes(
                body.getOrDefault("codes", List.of()),
                authentication != null ? authentication.getName() : null);
        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .statusCode(200)
                        .success(true)
                        .message(archived + " coupon code(s) archived")
                        .build()
        );
    }

    @PatchMapping("/admin/usage/{code}/restore")
    public ResponseEntity<ApiResponseDto<?>> restoreCoupon(@PathVariable String code) {
        couponService.restoreCouponCode(code);
        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .statusCode(200)
                        .success(true)
                        .message("Coupon code restored")
                        .build()
        );
    }
}
