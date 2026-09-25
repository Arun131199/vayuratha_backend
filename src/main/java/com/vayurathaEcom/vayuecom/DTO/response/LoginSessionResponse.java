package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LoginSessionResponse {
    private java.time.LocalDate date;
    private LocalDateTime loginAt;
    private LocalDateTime logoutAt;
    private String durationText;
}