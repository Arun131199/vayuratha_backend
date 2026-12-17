package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ServiceEnrollmentResponse {
    private Long id;
    private String serviceEnrollmentId;
    private String fullName;

    private Long serviceId;
    private String serviceName;

    private Long packageId;
    private String packageName;
    private BigDecimal amount;

    private String paymentStatus;
    private String paymentReference;

    private Long assignedPilotId;
    private String assignedPilotName;
    private String assignedPilotPhone;

    private String startJobOtp;
    private LocalDateTime jobStartedAt;
    private LocalDateTime jobCompletedAt;
    private com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus pilotJobStatus;
    private String email;
    private String mobileNumber;
    private String bookingDate;
    private String slotTime;
    private String address;
    private String additionalNotes;
    private EnrollmentStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private LocalDateTime cancelledAt;
    private String cancelledBy;
    private String cancelReasonCode;
    private String cancelReasonText;
    private BigDecimal cancellationFee;
    private BigDecimal refundAmount;
    private String refundStatus;
    private String refundId;
    private String refundFailureReason;
    private LocalDateTime refundedAt;
    private Integer rescheduleCount;
}