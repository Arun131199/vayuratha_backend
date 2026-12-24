package com.vayurathaEcom.vayuecom.enitity.coupon;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A coupon code staff add in the dashboard (the same code they made in Razorpay). The server works
 * out the discount from here, so the app can't change the price.
 */
@Entity
@Table(name = "promo_coupons", schema = "ecom",
        uniqueConstraints = @UniqueConstraint(name = "uk_promo_coupon_code", columnNames = "code"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromoCoupon {

    public static final String PERCENT = "PERCENT";
    public static final String FLAT = "FLAT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Stored in capitals; users can type it in any case. */
    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(length = 500)
    private String description;

    /** PERCENT or FLAT (rupees). */
    @Column(name = "discount_type", nullable = false, length = 10)
    private String discountType;

    @Column(name = "discount_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountValue;

    /** Largest discount in rupees for a percent coupon; empty means no cap. */
    @Column(name = "max_discount", precision = 12, scale = 2)
    private BigDecimal maxDiscount;

    /** Smallest price the coupon works on; empty means any price. */
    @Column(name = "min_amount", precision = 12, scale = 2)
    private BigDecimal minAmount;

    /** Comma list of RPC, COURSE, SERVICE, PRODUCT. */
    @Column(name = "applies_to", nullable = false, length = 60)
    private String appliesTo;

    /** Shown in the first-time popup in the app. Only one coupon is the welcome offer at a time. */
    @Builder.Default
    @Column(name = "welcome_offer", nullable = false)
    private boolean welcomeOffer = false;

    /** Advertised in the offer banner on the app's Home screen, to everyone. */
    @Builder.Default
    @ColumnDefault("false") // so adding the column works on a table that already has coupons
    @Column(name = "show_on_home", nullable = false)
    private boolean showOnHome = false;

    /** Popup only for users who signed up after this coupon became the welcome offer. */
    @Builder.Default
    @Column(name = "new_users_only", nullable = false)
    private boolean newUsersOnly = true;

    @Column(name = "welcome_since")
    private LocalDateTime welcomeSince;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    /** How many times it can be used in total; empty means no limit. */
    @Column(name = "usage_limit")
    private Integer usageLimit;

    /** How many times one user can use it. */
    @Builder.Default
    @Column(name = "per_user_limit", nullable = false)
    private Integer perUserLimit = 1;

    /** Razorpay offer / coupon id, for staff reference only. */
    @Column(name = "razorpay_ref", length = 80)
    private String razorpayRef;

    @Column(name = "created_by", length = 150)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
