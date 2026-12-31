package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CourseEnrollmentResponse {
    private Long id;
    private String enrollmentId;
    private Long userId;
    private String fullName;
    private String email;
    private String mobile;
    private String courseId;
    private String courseName;
    private String courseImage;
    private Integer progressPercent;
    private EnrollmentStatus status;
    private String certificateUrl;
    private String paymentId;
    private String paymentReference;
    private String paymentStatus;
    private Long courseDbId;
    private LocalDateTime certificateIssuedAt;
    private LocalDateTime completedAt;
    private LocalDateTime enrolledAt;

    // the other booking paid on the same order, e.g. RPC012
    private String bookedWith;
    private String comboName;

    // totalFee is empty for payments made before it was saved
    private java.math.BigDecimal totalFee;
    private java.math.BigDecimal amountPaid;
    private java.math.BigDecimal balance;

    // batch (slot) details
    private Long batchSlotId;
    private LocalDate batchStartDate;
    // true while the seat is only held and payment is still pending
    private Boolean slotOnHold;
}