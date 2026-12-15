package com.vayurathaEcom.vayuecom.repository.mobiletest;

import com.vayurathaEcom.vayuecom.enitity.ArchivedCouponCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ArchivedCouponCodeRepository extends JpaRepository<ArchivedCouponCode, Long> {
    boolean existsByCode(String code);

    void deleteByCode(String code);
}
