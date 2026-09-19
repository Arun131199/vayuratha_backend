package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.OrderReplacement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderReplacementRepository extends JpaRepository<OrderReplacement, Long> {
    List<OrderReplacement> findByUserId(Long userId);
    boolean existsByReplacementId(String replacementId);
}