package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CompanyLoginRequestDto {
    @Email
    @NotBlank
    private String email;

    @NotBlank
    private String password;
    private String deviceId;

}
