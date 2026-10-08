package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.PaymentOrderRequest;
import com.vayurathaEcom.vayuecom.DTO.request.PaymentVerifyRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.PaymentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payment")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/create-order")
    public ResponseEntity<ApiResponseDto<?>> createOrder(
            @Valid @RequestBody PaymentOrderRequest request
    ) {

        ApiResponseDto<?> response =
                paymentService.createOrder(request);

        return ResponseEntity
                .status(response.getStatusCode())
                .body(response);
    }

    @PostMapping("/verify")
    public ResponseEntity<ApiResponseDto<?>> verifyPayment(
            @Valid @RequestBody PaymentVerifyRequest request
    ) {

        ApiResponseDto<?> response =
                paymentService.verifyPayment(request);

        return ResponseEntity
                .status(response.getStatusCode())
                .body(response);
    }
}