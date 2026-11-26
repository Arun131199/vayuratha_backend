package com.vayurathaEcom.vayuecom.repository.mobiletest;

import com.vayurathaEcom.vayuecom.enitity.ScoreCoupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ScoreCouponRepository extends JpaRepository<ScoreCoupon, Long> {
    Optional<ScoreCoupon> findByCode(String code);
    boolean existsByCode(String code);
    List<ScoreCoupon> findByUserIdOrderByIdDesc(Long userId);

    @Modifying(clearAutomatically = true)
    @Query("""
            update ScoreCoupon c set c.used = true, c.usedAt = :now
            where c.code = :code and c.userId = :userId and c.used = false and c.expiresAt > :now
            """)
    int markUsed(@Param("code") String code, @Param("userId") Long userId, @Param("now") Instant now);
}
