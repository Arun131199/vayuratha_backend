package com.vayurathaEcom.vayuecom.DTO.coupon;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class CouponDtos {
    private CouponDtos() { }

    /** What staff fill in on the dashboard. */
    public record CouponRequest(
            String code,
            String title,
            String description,
            String discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscount,
            BigDecimal minAmount,
            List<String> appliesTo,
            Boolean welcomeOffer,
            Boolean newUsersOnly,
            Boolean showOnHome,
            Boolean active,
            LocalDateTime startsAt,
            LocalDateTime expiresAt,
            Integer usageLimit,
            Integer perUserLimit,
            String razorpayRef
    ) { }

    public record CouponView(
            Long id,
            String code,
            String title,
            String description,
            String discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscount,
            BigDecimal minAmount,
            List<String> appliesTo,
            boolean welcomeOffer,
            boolean newUsersOnly,
            boolean showOnHome,
            boolean active,
            LocalDateTime startsAt,
            LocalDateTime expiresAt,
            Integer usageLimit,
            Integer perUserLimit,
            String razorpayRef,
            long usedCount,
            String createdBy,
            LocalDateTime createdAt
    ) { }

    /** One coupon use, for the dashboard. */
    public record RedemptionView(
            Long id,
            String code,
            String target,
            String referenceId,
            String razorpayOrderId,
            String paymentId,
            Long userId,
            String userName,
            String userMobile,
            BigDecimal originalAmount,
            BigDecimal discountAmount,
            BigDecimal finalAmount,
            LocalDateTime usedAt
    ) { }

    /** App asks: what does this coupon do to this price? */
    /** withCourse: an RPC booking that also has an add-on course, so a course coupon works too. */
    public record CheckRequest(String code, String target, BigDecimal amount, Boolean withCourse) { }

    public record QuoteView(
            String code,
            String title,
            String target,
            BigDecimal originalAmount,
            BigDecimal discountAmount,
            BigDecimal finalAmount,
            String message
    ) { }

    /**
     * One offer in the Home banner. The time left is sent as seconds, so the countdown is right even
     * when the phone's clock or time zone is wrong. Null: the offer has no end date.
     */
    public record HomeOffer(
            Long couponId,
            String code,
            String title,
            String discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscount,
            BigDecimal minAmount,
            List<String> appliesTo,
            Long endsInSeconds
    ) { }

    /** The first-time popup in the app. */
    public record WelcomeOffer(
            Long couponId,
            String code,
            String title,
            String description,
            String discountText,
            List<String> appliesTo,
            LocalDateTime expiresAt
    ) { }
}
