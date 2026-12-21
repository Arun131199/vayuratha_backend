package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.RpcPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RpcPaymentRepository extends JpaRepository<RpcPayment, Long> {
    Optional<RpcPayment> findByRazorpayOrderId(String razorpayOrderId);
}
