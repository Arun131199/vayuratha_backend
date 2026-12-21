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

    /** One order at a time picks its number; released by itself when the transaction ends. */
    @org.springframework.data.jpa.repository.Query(value = "select 1 from pg_advisory_xact_lock(7204002)", nativeQuery = true)
    Integer lockOrderNumber();
    boolean existsByPaymentId(String paymentId);

    /** Holds the order until the transaction ends, so a cancel and a refund can never run twice together. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Query("""
            select o.id from Order o where o.refundStatus = 'PENDING'
            or (o.refundStatus = 'FAILED' and o.refundAttempts < :maxAttempts)""")
    List<Long> findRefundsToSync(@org.springframework.data.repository.query.Param("maxAttempts") int maxAttempts);

    List<Order> findByOrderStatus(OrderStatus status);
    List<Order> findByUserIdOrderByOrderedAtDesc(Long userId);

    /** The customer's orders with this product in the given status, newest first. */
    @org.springframework.data.jpa.repository.Query("""
            select distinct o.id, o.orderedAt from Order o join o.items i
            where o.userId = :userId and i.product.id = :productId and o.orderStatus = :status
            order by o.orderedAt desc""")
    List<Object[]> findOrdersWithProduct(@org.springframework.data.repository.query.Param("userId") Long userId,
                                         @org.springframework.data.repository.query.Param("productId") Long productId,
                                         @org.springframework.data.repository.query.Param("status") OrderStatus status);

}
