package com.vayurathaEcom.vayuecom.repository.mobiletest;

import com.vayurathaEcom.vayuecom.enitity.MobileTestAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MobileTestAttemptRepository extends JpaRepository<MobileTestAttempt, Long> {

    Optional<MobileTestAttempt> findByIdAndUserId(Long id, Long userId);

    Optional<MobileTestAttempt> findByPaymentId(Long paymentId);

    boolean existsByPaymentId(Long paymentId);

    boolean existsByTestId(Long testId);

    @Query("select a from MobileTestAttempt a where a.payment.id in :paymentIds")
    List<MobileTestAttempt> findByPaymentIds(@Param("paymentIds") Collection<Long> paymentIds);
}