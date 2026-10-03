package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcSlotReserveResponse {

    private String enrollmentId;

    private Long slotId;

    private boolean paymentRequired;

    private int holdMinutes;

    private LocalDateTime holdExpiresAt;
}