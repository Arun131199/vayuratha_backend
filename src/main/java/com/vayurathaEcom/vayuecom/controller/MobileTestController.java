package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.mobiletest.CurrentUser;
import com.vayurathaEcom.vayuecom.service.mobiletest.MobileTestPlayServiceImpl;
import com.vayurathaEcom.vayuecom.service.mobiletest.ScoreCouponServiceImpl;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/mobile")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class MobileTestController {

    private final MobileTestPlayServiceImpl playService;
    private final ScoreCouponServiceImpl couponService;
    private final CurrentUser currentUser;

    @GetMapping("/tests/default")
    public ResponseEntity<ApiResponseDto<?>> defaultTest() {
        currentUser.id();
        return respond("Live test fetched", playService.getDefaultTest());
    }

    @PostMapping("/tests/{testId}/payments")
    public ResponseEntity<ApiResponseDto<?>> initiatePayment(@PathVariable Long testId) {
        return respond("Payment order created", playService.initiatePayment(currentUser.id(), testId));
    }

    @PostMapping("/tests/payments/{paymentId}/confirm")
    public ResponseEntity<ApiResponseDto<?>> confirmPayment(@PathVariable Long paymentId,
                                                            @Valid @RequestBody ConfirmPaymentRequest request) {
        return respond("Payment verified", playService.confirmPayment(currentUser.id(), paymentId, request));
    }

    @PostMapping("/tests/{testId}/attempts")
    public ResponseEntity<ApiResponseDto<?>> start(@PathVariable Long testId) {
        return respond("Exam started", playService.startAttempt(currentUser.id(), testId));
    }

    @PostMapping("/tests/attempts/{attemptId}/submit")
    public ResponseEntity<ApiResponseDto<?>> submit(@PathVariable Long attemptId,
                                                    @Valid @RequestBody SubmitRequest request) {
        return respond("Exam submitted", playService.submit(currentUser.id(), attemptId, request));
    }

    @GetMapping("/tests/attempts/{attemptId}/result")
    public ResponseEntity<ApiResponseDto<?>> result(@PathVariable Long attemptId) {
        return respond("Result fetched", playService.getResult(currentUser.id(), attemptId));
    }

    @GetMapping("/coupons/my")
    public ResponseEntity<ApiResponseDto<?>> myCoupons() {
        return respond("Coupons fetched", couponService.myCoupons(currentUser.id()));
    }



    @GetMapping("/coupons/validate")
    public ResponseEntity<ApiResponseDto<?>> validate(@RequestParam String code) {
        return respond("Coupon valid", couponService.validate(currentUser.id(), code));
    }

    private ResponseEntity<ApiResponseDto<?>> respond(String message, Object data) {
        return ResponseEntity.status(HttpStatus.OK).body(ApiResponseDto.builder()
                .success(true)
                .statusCode(HttpStatus.OK.value())
                .message(message)
                .data(data)
                .build());
    }
}