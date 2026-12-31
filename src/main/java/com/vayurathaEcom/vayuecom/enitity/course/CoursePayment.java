package com.vayurathaEcom.vayuecom.enitity.course;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** The balance of a course, after an initial payment: paid online, or received by staff. */
@Entity
@Table(name = "course_payments", schema = "ecom")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CoursePayment {
    public static final String CREATED = "CREATED", PAID = "PAID";
    public static final String ONLINE = "ONLINE", OFFLINE = "OFFLINE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_id", nullable = false, length = 50)
    private String enrollmentId;

    @Column(name = "payment_type", nullable = false, length = 20)
    private String type;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "razorpay_order_id", unique = true, length = 100)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", length = 100)
    private String razorpayPaymentId;

    /** Staff who received the money. */
    @Column(name = "received_by", length = 150)
    private String receivedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;
}
