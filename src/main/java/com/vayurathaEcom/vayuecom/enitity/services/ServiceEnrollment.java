package com.vayurathaEcom.vayuecom.enitity.services;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "service_enrollment")
@org.hibernate.annotations.DynamicUpdate // a pilot location update must not write back an old date or pilot
@Builder
public class ServiceEnrollment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "Id" ,order = 0,skip = true)
    private long id;

    @Column(nullable = false,unique = true)
    @ExportColumn(header = "Service Enrollment Id",order = 1)
    private String serviceEnrollmentId;

    @Column(nullable = false)
    @ExportColumn(header = "Full Name",order = 2)
    private String fullName;

    @Column(nullable = false)
    @ExportColumn(header = "Service Name",order = 3)
    private String serviceName;

    @Email
    @Column(nullable = false)
    @ExportColumn(header = "Email",order = 4)
    private String email;

    @Column(nullable = false)
    @ExportColumn(header = "Mobile Number",order = 5)
    private String mobileNumber;

    @Column(nullable = false)
    @ExportColumn(header = "Booking Date",order = 6)
    private String bookingDate;

    @Column(nullable = false)
    @ExportColumn(header = "Slot Time",order = 7)
    private String slotTime;

    private Long serviceId;
    private java.math.BigDecimal amount;
    private String paymentStatus;        // PENDING_PAYMENT, PAID, FAILED, REFUNDED
    private String paymentReference;     // Razorpay / gateway order or payment id

    private Long assignedPilotId;
    private String assignedPilotName;
    private String assignedPilotPhone;

    private String startJobOtp;          // 4-digit OTP shown to customer, verified by pilot on arrival
    private java.time.LocalDateTime jobStartedAt;
    private java.time.LocalDateTime jobCompletedAt;
    private Long packageId;

    private Double siteLat;
    private Double siteLng;

    private Double pilotLat;
    private Double pilotLng;
    private String pilotCurrentArea;

    @Column(length = 150)
    private String packageName;

    @Column(nullable = false)
    @ExportColumn(header = "Address",order = 8)
    private String address;

    @Column(nullable = false)
    @ExportColumn(header = "Additional Notes",order = 9)
    private String additionalNotes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ExportColumn(header = "Status",order = 10)
    @Builder.Default
    private EnrollmentStatus status=EnrollmentStatus.PENDING;

    @CreationTimestamp
    @Column(nullable = false)
    @ExportColumn(header = "Created At",order = 11)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    @ExportColumn(header = "Updated At",order = 12)
    private LocalDateTime updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PilotJobStatus pilotJobStatus;

    private java.math.BigDecimal pilotPayout;
    @Column(name = "pilot_payout_id")
    private Long pilotPayoutId;
    private LocalDateTime pilotAssignedAt;
    private LocalDateTime pilotArrivedAt;
    /** Reminders already sent to the assigned pilot; cleared when another pilot accepts. */
    private LocalDateTime pilotDayReminderAt;
    private LocalDateTime pilotSoonReminderAt;
    /** How far from the site the pilot was when marking arrived, and the reason if that was too far or unknown. */
    @Column(name = "pilot_arrival_distance_m")
    private Integer pilotArrivalDistanceM;
    @Column(length = 400)
    private String pilotArrivalNote;
    private LocalDateTime pilotChecklistAt;

    @Builder.Default
    private Integer startOtpAttempts = 0;

    private LocalDateTime pilotLocationUpdatedAt;

    private LocalDateTime cancelledAt;

    @Column(length = 20)
    private String cancelledBy;

    @Column(length = 40)
    private String cancelReasonCode;

    @Column(length = 500)
    private String cancelReasonText;

    private java.math.BigDecimal cancellationFee;
    private java.math.BigDecimal refundAmount;

    @Column(length = 20)
    private String refundStatus;

    @Column(length = 60)
    private String refundId;

    @Column(length = 500)
    private String refundFailureReason;

    private Integer refundAttempts;

    /** Date changes made by the customer that count towards the limit. */
    private Integer rescheduleCount;
    /** Cancellation fee that was already due when the customer moved the date. */
    private java.math.BigDecimal rescheduleCancelFee;

    private LocalDateTime refundedAt;
}
