package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PaymentConfirmRequest {
    @NotNull
    private Long orderId;

    @NotBlank(message = "Payment ID required")
    private String paymentId;

    @NotBlank(message = "Payment status required")
    private String paymentStatus;
}
