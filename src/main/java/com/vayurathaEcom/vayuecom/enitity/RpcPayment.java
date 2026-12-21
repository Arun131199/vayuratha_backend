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
