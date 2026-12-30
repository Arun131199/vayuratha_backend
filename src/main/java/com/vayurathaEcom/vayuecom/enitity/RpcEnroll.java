package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "rpc_enrollment")
public class RpcEnroll {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "ID",order = 0,skip = true)
    private Long id;

    @Column(unique = true)
    @ExportColumn(header = "Enrollment ID",order = 1)
    private String enrollmentId;

    @Column(nullable = false, unique = false)
    @ExportColumn(header = "Username",order = 2)
    private String username;

    @Email
    @Column(nullable = false)
    @ExportColumn(header = "Email",order = 3)
    private String email;

    @Column(nullable = false)
    @ExportColumn(header = "Mobile",order = 4)
    private String mobile;

    @Column(nullable=false)
    @ExportColumn(header = "Age",order = 5)
    private String age;

    @Column(nullable=false)
    @ExportColumn(header = "Gender",order = 6)
    private String gender;

    @Column(nullable=false)
    @ExportColumn(header = "Address",order = 7)
    private String address;

    @Column(nullable=false)
    @ExportColumn(header = "City",order = 8)
    private String city;

    @Column(nullable=false)
    @ExportColumn(header = "State",order = 9)
    private String state;

    @Column(nullable = false)
    @ExportColumn(header = "Postal Code",order = 10)
    private String postalCode;


    @Column(nullable=false)
    @ExportColumn(header = "Country",order = 11)
    private String country;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ExportColumn(header = "Status",order = 12)
    @Builder.Default
    private EnrollmentStatus status=EnrollmentStatus.PENDING;

    @Column(nullable=false,name = "created_at")
    @ExportColumn(header = "Created At",order = 13)
    private LocalDateTime createdAt;

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    @ExportColumn(header = "Admin notes",order = 14)
    private String adminNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @ExportColumn(header = "Admin notes",order = 15)
    @JoinColumn(name = "batch_slot_id")
    private RpcBatchSlot batchSlot;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status")
    @ExportColumn(header = "Admin notes",order = 16)
    @Builder.Default
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(name = "razorpay_order_id")
    @ExportColumn(header = "Admin notes",order = 17)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id")
    @ExportColumn(header = "Admin notes",order = 18)
    private String razorpayPaymentId;

    @Column(name = "razorpay_signature", columnDefinition = "TEXT")
    private String razorpaySignature;

    @Column(
            name = "tenth_marksheet_url",
            columnDefinition = "TEXT"
    )
    private String tenthMarksheetUrl;

    @Column(
            name = "aadhaar_card_url",
            columnDefinition = "TEXT"
    )
    private String aadhaarCardUrl;

    @Column(
            name = "passport_url",
            columnDefinition = "TEXT"
    )
    private String passportUrl;

    /** Training centre the student picked. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "rpto_id")
    private Rpto rpto;

    /** App account that made this booking. Empty for walk-ins and older bookings. */
    @Column(name = "user_id")
    private Long userId;

    /** Fee agreed for this student. A later fee change does not touch it once something is paid. */
    @Column(name = "total_fee", precision = 12, scale = 2)
    @ExportColumn(header = "Total Fee",order = 19)
    private java.math.BigDecimal totalFee;

    @Column(name = "amount_paid", precision = 12, scale = 2)
    @ExportColumn(header = "Amount Paid",order = 20)
    private java.math.BigDecimal amountPaid;

    /** What a confirmed student still has to pay. Zero while nothing is paid. */
    public java.math.BigDecimal getBalance() {
        if (paymentStatus != PaymentStatus.SUCCESS || totalFee == null || amountPaid == null) return java.math.BigDecimal.ZERO;
        return totalFee.subtract(amountPaid).max(java.math.BigDecimal.ZERO);
    }

    /** Course paid together with this RPC, e.g. "Agri Spraying (CE0012)". For the dashboard. */
    @Column(name = "add_on_course", length = 600)
    private String addOnCourse;

    /** The student's RPC certificate in the private bucket. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "certificate_key", length = 200)
    private String certificateKey;

    @Column(name = "certificate_added_at")
    private LocalDateTime certificateAddedAt;

    @Column(name = "slot_reserved_at")
    private LocalDateTime slotReservedAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assigned_to", nullable = true)
    private CompanyUser assignedTo;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @PrePersist
    public void onCreate(){
        createdAt=LocalDateTime.now();
        updatedAt=LocalDateTime.now();
    }

    @PreUpdate
    public void onUpdate(){
        updatedAt=LocalDateTime.now();
    }

}