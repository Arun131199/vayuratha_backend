package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcPaymentVerifyResponse {

    private String enrollmentId;
    private java.math.BigDecimal amountPaid;
    private java.math.BigDecimal balance;

    // false -> payment is done but the held seat had already expired,
    //          the student has to choose a batch again
    private boolean slotConfirmed;

    // null -> no add-on course; false -> paid, but its seat expired: choose its batch again
    private Boolean addOnSlotConfirmed;
}