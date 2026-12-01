package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.CartItemType;
import com.vayurathaEcom.vayuecom.service.CartService;
import com.vayurathaEcom.vayuecom.service.mobiletest.CurrentUser;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class CartController {

    private final CartService cartService;
    private final CurrentUser currentUser;

    @PostMapping("/add/{userId}/{itemType}/{itemId}")
    public ResponseEntity<ApiResponseDto<?>> addToCart(
            @PathVariable @Positive Long userId,
            @PathVariable CartItemType itemType,
            @PathVariable @Positive Long itemId
    ) {
        assertOwner(userId);
        return ResponseEntity.ok(cartService.addToCart(userId, itemType, itemId));
    }

    @PutMapping("/quantity/{userId}/{itemType}/{itemId}/{quantity}")
    public ResponseEntity<ApiResponseDto<?>> updateQuantity(
            @PathVariable @Positive Long userId,
            @PathVariable CartItemType itemType,
            @PathVariable @Positive Long itemId,
            @PathVariable @Positive Integer quantity
    ) {
        assertOwner(userId);
        return ResponseEntity.ok(cartService.updateQuantity(userId, itemType, itemId, quantity));
    }

    @DeleteMapping("/remove/{userId}/{itemType}/{itemId}")
    public ResponseEntity<ApiResponseDto<?>> removeFromCart(
            @PathVariable @Positive Long userId,
            @PathVariable CartItemType itemType,
            @PathVariable @Positive Long itemId
    ) {
        assertOwner(userId);
        return ResponseEntity.ok(cartService.removeFromCart(userId, itemType, itemId));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getCart(@PathVariable @Positive Long userId) {
        assertOwner(userId);
        return ResponseEntity.ok(cartService.getUserCart(userId));
    }

    @GetMapping("/count/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getCount(@PathVariable @Positive Long userId) {
        assertOwner(userId);
        return ResponseEntity.ok(cartService.getCartCount(userId));
    }

    @GetMapping("/check/{userId}/{itemType}/{itemId}")
    public ResponseEntity<ApiResponseDto<?>> isInCart(
            @PathVariable @Positive Long userId,
            @PathVariable CartItemType itemType,
            @PathVariable @Positive Long itemId
    ) {
        assertOwner(userId);
        return ResponseEntity.ok(cartService.isInCart(userId, itemType, itemId));
    }

    @DeleteMapping("/clear/{userId}")
    public ResponseEntity<ApiResponseDto<?>> clearCart(@PathVariable @Positive Long userId) {
        assertOwner(userId);
        return ResponseEntity.ok(cartService.clearCart(userId));
    }

    /** The userId in the URL must be the logged-in mobile user. */
    private void assertOwner(Long userId) {
        if (!currentUser.id().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only access your own cart");
        }
    }
}