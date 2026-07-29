package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ServiceEnrollmentRequestDto {

    @NotBlank(message = "Name is required")
    private String fullName;

    @NotBlank(message = "Service name is required")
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

}
