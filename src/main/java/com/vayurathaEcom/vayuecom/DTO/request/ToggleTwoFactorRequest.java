package com.vayurathaEcom.vayuecom.DTO.request;

import lombok.Data;

@Data
public class ToggleTwoFactorRequest {
    private boolean enabled;
    private String otp;
}