package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.CartService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class CartController {
    private final CartService cartService;

    @PostMapping("add/{userId}/{serviceId}")
    public ResponseEntity<ApiResponseDto<?>> addToCart(@PathVariable Long userId,@PathVariable Long serviceId){
        if(userId<=0||serviceId<=0){
            return ResponseEntity.badRequest().body(
                    ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("Invalid user or "+"Service Id")
                            .build()
            );
        }

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(cartService.addToCart(
                        userId, serviceId));
    }

    @DeleteMapping("/remove/{userId}/{serviceId}")
    public ResponseEntity<ApiResponseDto<?>> removeFromCart(@PathVariable Long userId,@PathVariable Long serviceId) {
        return ResponseEntity.ok(cartService.removeFromCart(userId, serviceId));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponseDto<?>>getCart(@PathVariable Long userId) {
        if (userId <= 0) {
            return ResponseEntity
                    .badRequest()
                    .body(ApiResponseDto.builder()
                            .success(false)
                            .statusCode(400)
                            .message("Invalid user ID")
                            .build());
        }

        return ResponseEntity.ok(cartService.getUserCart(userId));
    }

    @GetMapping("/count/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getCount(@PathVariable Long userId) {
        return ResponseEntity.ok(cartService.getCartCount(userId));
    }

    @GetMapping("/check/{userId}/{serviceId}")
    public ResponseEntity<ApiResponseDto<?>>isInCart(@PathVariable Long userId,@PathVariable Long serviceId) {
        return ResponseEntity.ok(cartService.isInCart(userId, serviceId));
    }

    @DeleteMapping("/clear/{userId}")
    public ResponseEntity<ApiResponseDto<?>> clearCart(@PathVariable Long userId) {
        return ResponseEntity.ok(cartService.clearCart(userId));
    }
}
