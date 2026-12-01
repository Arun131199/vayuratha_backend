package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.WishlistItemType;
import com.vayurathaEcom.vayuecom.service.WishlistService;
import com.vayurathaEcom.vayuecom.service.mobiletest.CurrentUser;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/wishlist")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class WishlistController {

    private final WishlistService wishlistService;
    private final CurrentUser currentUser;

    @PostMapping("/toggle/{userId}/{itemType}/{itemId}")
    public ResponseEntity<ApiResponseDto<?>> toggle(
            @PathVariable @Positive Long userId,
            @PathVariable WishlistItemType itemType,
            @PathVariable @Positive Long itemId
    ) {
        assertOwner(userId);
        return ResponseEntity.ok(wishlistService.toggle(userId, itemType, itemId));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getWishlist(@PathVariable @Positive Long userId) {
        assertOwner(userId);
        return ResponseEntity.ok(wishlistService.getUserWishList(userId));
    }

    @GetMapping("/check/{userId}/{itemType}/{itemId}")
    public ResponseEntity<ApiResponseDto<?>> isWishlisted(
            @PathVariable @Positive Long userId,
            @PathVariable WishlistItemType itemType,
            @PathVariable @Positive Long itemId
    ) {
        assertOwner(userId);
        return ResponseEntity.ok(wishlistService.isWishListed(userId, itemType, itemId));
    }

    @DeleteMapping("/remove/{userId}/{itemType}/{itemId}")
    public ResponseEntity<ApiResponseDto<?>> remove(
            @PathVariable @Positive Long userId,
            @PathVariable WishlistItemType itemType,
            @PathVariable @Positive Long itemId
    ) {
        assertOwner(userId);
        return ResponseEntity.ok(wishlistService.remove(userId, itemType, itemId));
    }

    @GetMapping("/count/{userId}")
    public ResponseEntity<ApiResponseDto<?>> count(@PathVariable @Positive Long userId) {
        assertOwner(userId);
        return ResponseEntity.ok(wishlistService.getWishListCount(userId));
    }

    @DeleteMapping("/clear/{userId}")
    public ResponseEntity<ApiResponseDto<?>> clear(@PathVariable @Positive Long userId) {
        assertOwner(userId);
        return ResponseEntity.ok(wishlistService.clearWhishList(userId));
    }

    /** The userId in the URL must be the logged-in mobile user. */
    private void assertOwner(Long userId) {
        if (!currentUser.id().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only access your own wishlist");
        }
    }
}