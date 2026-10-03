package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcPaymentResponse {

    private String enrollmentId;

    private String razorpayOrderId;

    private String keyId;

    private Long amount;

    private String currency;

    private String paymentStatus;

    private String enrollmentStatus;
}