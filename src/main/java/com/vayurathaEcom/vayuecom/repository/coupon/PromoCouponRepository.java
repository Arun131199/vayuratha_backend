package com.vayurathaEcom.vayuecom.repository.coupon;

import com.vayurathaEcom.vayuecom.enitity.coupon.PromoCoupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PromoCouponRepository extends JpaRepository<PromoCoupon, Long> {
    Optional<PromoCoupon> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    List<PromoCoupon> findAllByOrderByIdDesc();

    Optional<PromoCoupon> findFirstByWelcomeOfferTrueAndActiveTrueOrderByIdDesc();

    List<PromoCoupon> findByShowOnHomeTrueAndActiveTrue();

    @Modifying
    @Query("update PromoCoupon c set c.welcomeOffer = false where c.welcomeOffer = true and c.id <> :keep")
    int clearOtherWelcomeOffers(@Param("keep") Long keep);
}
