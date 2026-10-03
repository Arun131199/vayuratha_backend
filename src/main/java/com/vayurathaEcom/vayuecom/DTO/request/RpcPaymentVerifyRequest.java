package com.vayurathaEcom.vayuecom.DTO.request;

import lombok.Data;

@Data
public class RpcPaymentVerifyRequest {
    private String enrollmentId;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private String razorpaySignature;
}