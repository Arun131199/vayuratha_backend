package com.vayurathaEcom.vayuecom.repository.coupon;

import com.vayurathaEcom.vayuecom.enitity.coupon.CouponRedemption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CouponRedemptionRepository extends JpaRepository<CouponRedemption, Long> {
    Optional<CouponRedemption> findByRazorpayOrderId(String razorpayOrderId);

    long countByCouponIdAndStatus(Long couponId, String status);

    long countByCouponIdAndUserIdAndStatus(Long couponId, Long userId, String status);

    List<CouponRedemption> findByStatusOrderByUsedAtDesc(String status);

    /** The coupon use on one booking / order, found by its id or by its Razorpay order or payment id. */
    @Query("""
            select r from CouponRedemption r
            where r.status = 'USED'
              and ((:ref is not null and r.referenceId = :ref)
                   or (:pay is not null and (r.razorpayOrderId = :pay or r.paymentId = :pay)))
            order by r.id desc
            """)
    List<CouponRedemption> findUsedFor(@Param("ref") String referenceId, @Param("pay") String paymentRef);

    @Query("select r from CouponRedemption r where r.status = 'USED' and r.userId in :userIds order by r.usedAt asc, r.id asc")
    List<CouponRedemption> findUsedByUsers(@Param("userIds") Collection<Long> userIds);
}
