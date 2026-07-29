package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RpcRequestDTO {
    @NotBlank(message = "Name is required")
    private String username;
    @NotBlank(message = "email is required")
    private String email;
    @NotBlank(message = "mobile is required")
    private String mobile;
    @NotBlank(message = "enter the street address with land mark")
    private String address;
    @NotBlank(message = "postal code is required")
    private String postalCode;
    @NotBlank(message = "city is required")
    private String city;
    @NotBlank(message = "age is required")
    private String age;
    @NotBlank(message = "gender is required")
    private String gender;
    @NotBlank(message = "state is required")
    private String state;
    private String country;
}
