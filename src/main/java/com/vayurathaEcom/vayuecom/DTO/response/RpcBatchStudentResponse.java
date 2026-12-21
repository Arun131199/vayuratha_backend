package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcBatchStudentResponse {

    private Long rpcEnrollId;
    private java.math.BigDecimal totalFee;
    private java.math.BigDecimal amountPaid;
    private java.math.BigDecimal balance;

    private String enrollmentId;

    private String username;

    private String email;

    private String mobile;

    private String paymentStatus;

    private String enrollmentStatus;

    private boolean onHold;
}