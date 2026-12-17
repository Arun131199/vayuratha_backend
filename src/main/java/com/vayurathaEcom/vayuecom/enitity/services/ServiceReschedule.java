package com.vayurathaEcom.vayuecom.enitity.services;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One date change of a service booking. A change with a fee is saved before the payment, so a paid fee is never lost. */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "service_reschedule", indexes = @Index(name = "idx_service_reschedule_enrollment", columnList = "enrollment_id"))
public class ServiceReschedule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_id", nullable = false)
    private Long enrollmentId;

    private String oldDate;
    private String oldSlot;

    @Column(nullable = false)
    private String newDate;

    @Column(nullable = false)
    private String newSlot;

    /** CUSTOMER or ADMIN */
    @Column(nullable = false, length = 20)
    private String changedBy;

    @Column(length = 180)
    private String changedByEmail;

    /** Pilot who lost the job because of this change. */
    private String releasedPilotName;

    /** AWAITING_PAYMENT, DONE, REJECTED (paid, but the date could no longer be changed), EXPIRED (never paid) */
    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal fee;

    @Column(length = 60, unique = true)
    private String razorpayOrderId;

    @Column(length = 60)
    private String paymentId;

    /** Only for REJECTED: PENDING, PROCESSED, FAILED */
    @Column(length = 20)
    private String refundStatus;

    @Column(length = 60)
    private String refundId;

    @Column(length = 500)
    private String failureReason;

    @Column(nullable = false)
    @Builder.Default
    private Integer refundAttempts = 0;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime doneAt;
}
