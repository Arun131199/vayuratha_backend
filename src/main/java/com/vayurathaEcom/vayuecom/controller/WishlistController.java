package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.WishlistService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/wishlist")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class WishlistController {
    private final WishlistService wishlistService;

    @PostMapping("/toggle/{userId}/{serviceId}")
    public ResponseEntity<ApiResponseDto<?>> toggle(@PathVariable Long userId,@PathVariable Long serviceId) {
        if (userId <= 0 || serviceId <= 0) {
            return ResponseEntity
                    .badRequest()
                    .body(ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("Invalid user or " +
                                    "service ID")
                            .build());
        }
        return ResponseEntity.ok(wishlistService.toggle(userId, serviceId));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getWishlist(@PathVariable Long userId) {
        if (userId <= 0) {
            return ResponseEntity
                    .badRequest()
                    .body(ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("Invalid user ID")
                            .build());
        }
        return ResponseEntity.ok(wishlistService.getUserWishList(userId));
    }

    @GetMapping("/check/{userId}/{serviceId}")
    public ResponseEntity<ApiResponseDto<?>> isWishlisted(@PathVariable Long userId,@PathVariable Long serviceId) {
        return ResponseEntity.ok(wishlistService.isWishListed(userId, serviceId));
    }

    @GetMapping("/count/{userId}")
    public ResponseEntity<ApiResponseDto<?>> count(@PathVariable Long userId) {
        return ResponseEntity.ok(wishlistService.getWishListCount(userId));
    }

    @DeleteMapping("/clear/{userId}")
    public ResponseEntity<ApiResponseDto<?>> clear(@PathVariable Long userId) {
        if (userId <= 0) {
            return ResponseEntity
                    .badRequest()
                    .body(ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("Invalid user ID")
                            .build());
        }

        return ResponseEntity.ok(wishlistService.clearWhishList(userId));
    }
}
