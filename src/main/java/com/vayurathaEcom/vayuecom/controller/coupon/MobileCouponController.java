package com.vayurathaEcom.vayuecom.controller.coupon;

import com.vayurathaEcom.vayuecom.DTO.coupon.CouponDtos.CheckRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.security.AccessGuard;
import com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** App: check a coupon at checkout, and the first-time welcome popup. */
@RestController
@RequestMapping("/api/mobile/coupons")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class MobileCouponController {
    private final PromoCouponService service;
    private final AccessGuard accessGuard;

    @PostMapping("/check")
    public ResponseEntity<ApiResponseDto<?>> check(@RequestBody CheckRequest request) {
        return ok("Coupon applied", service.check(accessGuard.requireMobileUserId(), request));
    }

    /** Offers for the Home banner. Open to guests: these coupons are meant to be advertised. */
    @GetMapping("/home")
    public ResponseEntity<ApiResponseDto<?>> home() {
        return ok("Home offers", service.homeOffers(accessGuard.mobileUserId()));
    }

    @GetMapping("/welcome")
    public ResponseEntity<ApiResponseDto<?>> welcome() {
        return ok("Welcome offer", service.welcomeFor(accessGuard.requireMobileUserId()).orElse(null));
    }

    /** The user closed or claimed the popup: don't show it again. */
    @PostMapping("/welcome/{couponId}/seen")
    public ResponseEntity<ApiResponseDto<?>> seen(@PathVariable Long couponId,
                                                  @RequestParam(defaultValue = "false") boolean claimed) {
        service.markSeen(accessGuard.requireMobileUserId(), couponId, claimed);
        return ok("Saved", null);
    }

    private ResponseEntity<ApiResponseDto<?>> ok(String message, Object data) {
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200).message(message).data(data).build());
    }
}
