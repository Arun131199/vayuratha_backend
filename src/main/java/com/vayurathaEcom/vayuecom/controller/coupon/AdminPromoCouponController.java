package com.vayurathaEcom.vayuecom.controller.coupon;

import com.vayurathaEcom.vayuecom.DTO.coupon.CouponDtos.CouponRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/** Dashboard: the coupon codes staff made in Razorpay, and where they were used. */
@RestController
@RequestMapping("/api/admin/promo-coupons")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class AdminPromoCouponController {
    private final PromoCouponService service;

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> list() {
        require("COUPONS_READ");
        return ok("Coupons", service.list());
    }

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> create(@RequestBody CouponRequest request, Authentication auth) {
        require("COUPONS_WRITE");
        return ok("Coupon added", service.create(request, auth != null ? auth.getName() : null));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> update(@PathVariable Long id, @RequestBody CouponRequest request) {
        require("COUPONS_UPDATE");
        return ok("Coupon updated", service.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> delete(@PathVariable Long id) {
        require("COUPONS_DELETE");
        service.delete(id);
        return ok("Coupon deleted", null);
    }

    @GetMapping("/usage")
    public ResponseEntity<ApiResponseDto<?>> usage() {
        require("COUPONS_READ");
        return ok("Coupon usage", service.usage());
    }

    /** The coupon on one booking or order: by its id, or by its Razorpay order / payment id. */
    @GetMapping("/usage/lookup")
    public ResponseEntity<ApiResponseDto<?>> lookup(@RequestParam(required = false) String ref,
                                                    @RequestParam(required = false) String pay) {
        // Shown on enquiry, booking, order and user pages, so any staff member who can open them may see it
        return ok("Coupon used", service.usageFor(ref, pay).orElse(null));
    }

    /** First coupon each of these app users used. */
    @GetMapping("/first-use")
    public ResponseEntity<ApiResponseDto<?>> firstUse(@RequestParam List<Long> userIds) {
        // Shown on the app users list
        return ok("First coupon use", service.firstUseByUsers(userIds.stream().limit(500).toList()));
    }

    /**
     * Permission check here, not in SecurityConfig: its rule chain is at the Java compiler's limit.
     * SecurityConfig already lets only staff into /api/admin/**.
     */
    private static void require(String permission) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Set<String> allowed = Set.of("PERMISSION_" + permission, "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
        boolean ok = auth != null && auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(allowed::contains);
        if (!ok) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to do this");
    }

    private ResponseEntity<ApiResponseDto<?>> ok(String message, Object data) {
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200).message(message).data(data).build());
    }
}
