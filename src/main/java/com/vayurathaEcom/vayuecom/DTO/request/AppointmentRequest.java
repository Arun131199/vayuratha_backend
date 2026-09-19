package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AppointmentRequest {

    @NotBlank(message = "Full name is required")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email")
    private String email;

    private Long userId;

    @NotBlank(message = "Mobile number is required")
    private String mobile;

    @NotBlank(message = "Service is required")
    private String service;

    @NotBlank(message = "Address is required")
    private String address;

    @NotBlank(message = "Date is required")
    private String appointmentDate;

    @NotBlank(message = "Time is required")
    private String appointmentTime;
}