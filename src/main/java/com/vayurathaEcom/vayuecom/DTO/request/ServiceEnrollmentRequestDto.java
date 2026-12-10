package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ServiceEnrollmentRequestDto {

    @NotBlank(message = "Name is required")
    private String fullName;

    @NotNull(message = "Package selection is required")
    private Long packageId;

    private Long serviceId;

    private String serviceName;

    @NotBlank(message = "Email is required")
    private String email;

    @NotBlank(message = "Mobile Number is required")
    private String mobileNumber;

    @NotBlank(message = "Booking Date is required")
    private String bookingDate;

    @NotBlank(message = "Slot Time is required")
    private String slotTime;

    @NotBlank(message = "Address is required")
    private String address;

    @NotBlank(message = "Additional Notes is required")
    private String additionalNotes;

    private String paymentReference;
    private Double siteLat;
    private Double siteLng;
}