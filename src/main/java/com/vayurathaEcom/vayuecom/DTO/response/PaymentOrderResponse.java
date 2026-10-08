package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentOrderResponse {

    private String referenceId;

    private String paymentType;

    private String razorpayOrderId;

    private String keyId;

    private Long amount;

    private String currency;

    private String paymentStatus;
}