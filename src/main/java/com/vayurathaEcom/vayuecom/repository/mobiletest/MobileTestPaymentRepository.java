package com.vayurathaEcom.vayuecom.repository.mobiletest;

import com.vayurathaEcom.vayuecom.enitity.MobileTestPayment;
import com.vayurathaEcom.vayuecom.enitity.MobileTestPayment.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MobileTestPaymentRepository extends JpaRepository<MobileTestPayment, Long> {
    Optional<MobileTestPayment> findByIdAndUserId(Long id, Long userId);
    Optional<MobileTestPayment> findByGatewayOrderId(String gatewayOrderId);
    List<MobileTestPayment> findByUserIdAndTestIdAndStatusOrderByIdDesc(Long userId, Long testId, PaymentStatus status);
    Page<MobileTestPayment> findByTestId(Long testId, Pageable pageable);
    Page<MobileTestPayment> findByTestIdAndStatus(Long testId, PaymentStatus status, Pageable pageable);
}
