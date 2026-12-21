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

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCode(String code);

    List<ScoreCoupon> findByUserIdOrderByIdDesc(Long userId);

    @Modifying(clearAutomatically = true)
    @Query("""
            update ScoreCoupon c
               set c.used = true,
                   c.usedAt = :now,
                   c.expiresAt = :now
             where UPPER(c.code) = UPPER(:code)
               and c.userId = :userId
               and c.used = false
               and c.expiresAt > :now
            """)
    int markUsed(@Param("code") String code,
                 @Param("userId") Long userId,
                 @Param("now") Instant now);

    Optional<ScoreCoupon> findFirstByUserIdAndCodeIgnoreCaseOrderByIdDesc(Long userId, String code);

    Optional<ScoreCoupon> findFirstByUserIdAndCodeIgnoreCaseAndUsedFalseOrderByIdDesc(Long userId, String code);

    long countByCodeIgnoreCase(String code);

    @Query("""
            select c.code,
                   max(c.discountPercent),
                   count(c),
                   sum(case when c.used = true then 1 else 0 end),
                   sum(case when c.used = false and c.expiresAt > :now then 1 else 0 end)
              from ScoreCoupon c
             group by c.code
             order by max(c.discountPercent) asc
            """)
    List<Object[]> findCouponUsageStats(@Param("now") Instant now);
}