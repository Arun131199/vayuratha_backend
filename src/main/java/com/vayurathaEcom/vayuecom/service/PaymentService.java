package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.PaymentOrderRequest;
import com.vayurathaEcom.vayuecom.DTO.request.PaymentVerifyRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface PaymentService {

    ApiResponseDto<?> createOrder(PaymentOrderRequest request);

    ApiResponseDto<?> verifyPayment(PaymentVerifyRequest request);
}