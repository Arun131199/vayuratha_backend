package com.vayurathaEcom.vayuecom.controller;
import com.vayurathaEcom.vayuecom.DTO.response
        .ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response
        .UserProfileSummaryResponse;
import com.vayurathaEcom.vayuecom.repository
        .CartRepository;
import com.vayurathaEcom.vayuecom.repository
        .WishlistRepository;
import com.vayurathaEcom.vayuecom.serviceImpl
        .CartServiceImpl;
import com.vayurathaEcom.vayuecom.serviceImpl
        .WishlistServiceImpl;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/user-profile")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class UserProfileController {
    private final WishlistServiceImpl wishlistService;
    private final CartServiceImpl cartService;
    private final WishlistRepository wishlistRepository;
    private final CartRepository cartRepository;

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getProfile(@PathVariable Long userId) {

        // Wishlist
        var wishlist = wishlistRepository.findByUserId(userId)
                .stream()
                .map(wishlistService::toResponse)
                .toList();

        // Cart
        var cart = cartRepository
                .findByUserId(userId)
                .stream()
                .map(cartService::toCartResponse)
                .toList();

        UserProfileSummaryResponse summary =
                UserProfileSummaryResponse.builder()
                        .userId(userId)
                        .wishlist(wishlist)
                        .wishlistCount(wishlist.size())
                        .cart(cart)
                        .cartCount(cart.size())
                        .build();

        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message("Profile fetched for " +
                                "user: " + userId)
                        .data(summary)
                        .build());
    }
}
