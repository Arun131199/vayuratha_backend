package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.OtpType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Builder
public class OtpVerifyRequestDto {
    @NotBlank(message = "Identifier is required")
    private String identifier;

    @NotBlank(message = "OTP is required")
    private String otp;

    @NotNull(message = "OTP type is required")
    private OtpType otpType;
}
