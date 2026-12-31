package com.vayurathaEcom.vayuecom.enitity.course;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enitity.CourseBatchSlot;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "course_enrollments")
@Builder
public class CourseEnrollment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "Id", order = 0, skip = true)
    private Long id;

    @Column(nullable = false, unique = true)
    @ExportColumn(header = "Enrollment ID", order = 1)
    private String enrollmentId;

    @Column
    @ExportColumn(header = "User ID", order = 2)
    private Long userId;

    @Column(nullable = false)
    @ExportColumn(header = "Full Name", order = 3)
    private String fullName;

    @Column(nullable = false)
    @ExportColumn(header = "Email", order = 4)
    private String email;

    @Column(nullable = false)
    @ExportColumn(header = "Mobile Number", order = 5)
    private String mobile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    @ExportColumn(header = "Course", order = 6)
    private CoursesEntity course;

    @Column(nullable = false)
    @ExportColumn(header = "Progress %", order = 8)
    @Builder.Default
    private Integer progressPercent = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ExportColumn(header = "Status", order = 9)
    @Builder.Default
    private EnrollmentStatus status = EnrollmentStatus.PENDING;


    @Column(name = "certificate_url")
    @ExportColumn(header = "Certificate", order = 10)
    private String certificateUrl;

    @Column(name = "certificate_issued_at")
    private LocalDateTime certificateIssuedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "enrolled_at", updatable = false)
    @ExportColumn(header = "Enrolled At", order = 11)
    private LocalDateTime enrolledAt;

    // Razorpay payment id of the successful payment
    @Column(name = "payment_id")
    @ExportColumn(header = "PaymentId", order = 12)
    private String paymentId;

    // Razorpay order id of the successful payment
    @Column(name = "payment_reference")
    @ExportColumn(header = "Payment Reference", order = 13)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status")
    @ExportColumn(header = "Payment Status", order = 14)
    @Builder.Default
    private com.vayurathaEcom.vayuecom.enums.PaymentStatus paymentStatus = com.vayurathaEcom.vayuecom.enums.PaymentStatus.PENDING;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    private String adminNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_batch_slot_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private CourseBatchSlot batchSlot;

    @Column(name = "slot_reserved_at")
    private LocalDateTime slotReservedAt;

    @Column(name = "razorpay_order_id")
    private String razorpayOrderId;

    /** This course was picked as an add-on while booking another course: that booking's id, e.g. RPC012 or CE0005. */
    @Column(name = "bundle_with", length = 50)
    private String bundleWith;

    /** The combo this course was bought in, on the add-on course of the pair. */
    @Column(name = "combo_name")
    private String comboName;

    /** The add-on course that is on this booking's payment order. */
    @Column(name = "add_on_enrollment_id", length = 50)
    private String addOnEnrollmentId;

    /** This course's share of the open payment order, after the coupon. */
    @Column(name = "order_amount", precision = 12, scale = 2)
    private java.math.BigDecimal orderAmount;

    /** The whole fee of this course on the open payment order; orderAmount is the part paid with that order. */
    @Column(name = "order_fee", precision = 12, scale = 2)
    private java.math.BigDecimal orderFee;

    /** The fee agreed when the first payment was made. */
    @Column(name = "total_fee", precision = 12, scale = 2)
    private java.math.BigDecimal totalFee;

    /** What a confirmed student still has to pay. */
    public java.math.BigDecimal balance() {
        if (paymentStatus != com.vayurathaEcom.vayuecom.enums.PaymentStatus.SUCCESS || totalFee == null || amountPaid == null) return java.math.BigDecimal.ZERO;
        return totalFee.subtract(amountPaid).max(java.math.BigDecimal.ZERO);
    }

    /** What was paid for this course. Empty for payments made before this was saved. */
    @Column(name = "amount_paid", precision = 12, scale = 2)
    private java.math.BigDecimal amountPaid;

    /** Picked as an add-on but not paid: the customer did not start this course on its own. */
    public boolean unpaidAddOn() {
        return bundleWith != null && paymentStatus != com.vayurathaEcom.vayuecom.enums.PaymentStatus.SUCCESS;
    }

    @Column(name = "razorpay_signature", columnDefinition = "TEXT")
    @ToString.Exclude
    private String razorpaySignature;
}