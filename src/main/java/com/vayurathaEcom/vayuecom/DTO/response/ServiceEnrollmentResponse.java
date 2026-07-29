package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ServiceEnrollmentResponse {
    private Long id;
    private String serviceEnrollmentId;
    private String fullName;
    private String serviceName;
    private String email;
    private String mobileNumber;
    private String bookingDate;
    private String slotTime;
    private String address;
    private String additionalNotes;
    private EnrollmentStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
