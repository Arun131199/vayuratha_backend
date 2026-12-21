package com.vayurathaEcom.vayuecom.repository.coupon;

import com.vayurathaEcom.vayuecom.enitity.coupon.WelcomeOfferSeen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WelcomeOfferSeenRepository extends JpaRepository<WelcomeOfferSeen, Long> {
    Optional<WelcomeOfferSeen> findByUserIdAndCouponId(Long userId, Long couponId);
}
