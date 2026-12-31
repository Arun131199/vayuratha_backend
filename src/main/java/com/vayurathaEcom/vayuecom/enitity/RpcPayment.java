package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One payment of an RPC student: an online Razorpay order, or money staff collected directly. */
@Entity
@Table(name = "rpc_payments", schema = "ecom")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcPayment {

    public static final String CREATED = "CREATED";
    public static final String PAID = "PAID";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_id", nullable = false, length = 50)
    private String enrollmentId;

    /** INITIAL, FULL, BALANCE or OFFLINE */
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

    /** Course bought together with the RPC on this order. {@link #amount} is the RPC part only. */
    @Column(name = "add_on_enrollment_id", length = 50)
    private String addOnEnrollmentId;

    /** The part of the add-on course paid with this order. */
    @Column(name = "add_on_amount", precision = 12, scale = 2)
    private BigDecimal addOnAmount;

    /** The whole fee of the add-on course. */
    @Column(name = "add_on_fee", precision = 12, scale = 2)
    private BigDecimal addOnFee;

    /** The RPC fee this order was made for, after the coupon or combo price. Empty for balance payments. */
    @Column(precision = 12, scale = 2)
    private BigDecimal fee;

    @Column(length = 300)
    private String note;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
