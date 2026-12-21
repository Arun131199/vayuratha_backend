package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RpcMarkPaidRequest {
    // Rupees collected now. Null: everything that is still due
    private java.math.BigDecimal amount;


    // Primary key (id) of the rpc_enrollment row
    @NotNull(message = "Student is required")
    private Long rpcEnrollId;

    @Size(max = 300, message = "Payment note is too long")
    private String paymentNote;
}