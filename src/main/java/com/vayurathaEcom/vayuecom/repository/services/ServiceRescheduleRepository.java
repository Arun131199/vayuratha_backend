package com.vayurathaEcom.vayuecom.repository.services;

import com.vayurathaEcom.vayuecom.enitity.services.ServiceReschedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ServiceRescheduleRepository extends JpaRepository<ServiceReschedule, Long> {
    Optional<ServiceReschedule> findByRazorpayOrderIdAndEnrollmentId(String razorpayOrderId, Long enrollmentId);

    List<ServiceReschedule> findByEnrollmentIdAndStatusInOrderByIdDesc(Long enrollmentId, List<String> statuses);

    @Query("select r.id from ServiceReschedule r where r.status = 'AWAITING_PAYMENT' and r.createdAt < :before")
    List<Long> findUnsettled(@Param("before") LocalDateTime before);

    @Query("""
            select r.id from ServiceReschedule r where r.status = 'REJECTED'
            and (r.refundStatus = 'PENDING' or (r.refundStatus = 'FAILED' and r.refundAttempts < :maxAttempts))""")
    List<Long> findRefundsToSync(@Param("maxAttempts") int maxAttempts);
}
