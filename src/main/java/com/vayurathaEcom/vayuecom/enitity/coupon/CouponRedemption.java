package com.vayurathaEcom.vayuecom.enitity.coupon;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One use of a coupon. Made PENDING when the payment order is created with the coupon, and USED when
 * that payment succeeds, so an unpaid attempt never uses up the coupon.
 */
@Entity
@Table(name = "coupon_redemptions", schema = "ecom",
        uniqueConstraints = @UniqueConstraint(name = "uk_coupon_redemption_order", columnNames = "razorpay_order_id"),
        indexes = {
                @Index(name = "ix_coupon_redemption_user", columnList = "user_id"),
                @Index(name = "ix_coupon_redemption_code", columnList = "code"),
                @Index(name = "ix_coupon_redemption_ref", columnList = "target, reference_id")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CouponRedemption {

    public static final String PENDING = "PENDING";
    public static final String USED = "USED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "coupon_id")
    private Long couponId;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(name = "user_id")
    private Long userId;

    /** RPC, COURSE, SERVICE or PRODUCT */
    @Column(nullable = false, length = 10)
    private String target;

    /** Enrollment id, order id or booking id; empty until the booking exists. */
    @Column(name = "reference_id", length = 60)
    private String referenceId;

    @Column(name = "razorpay_order_id", length = 60)
    private String razorpayOrderId;

    @Column(name = "payment_id", length = 60)
    private String paymentId;

    @Column(name = "original_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal originalAmount;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "final_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal finalAmount;

    @Column(nullable = false, length = 10)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
