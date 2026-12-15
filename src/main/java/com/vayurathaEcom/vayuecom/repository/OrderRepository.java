package com.vayurathaEcom.vayuecom.repository;


import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order,Long>, JpaSpecificationExecutor<Order> {
    List<Order> findByUserId(Long userId);
    Optional<Order> findByOrderId(String orderId);
    boolean existsByOrderId(String orderId);
    boolean existsByPaymentId(String paymentId);

    List<Order> findByOrderStatus(OrderStatus status);
    List<Order> findByUserIdOrderByOrderedAtDesc(Long userId);

}
