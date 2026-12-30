package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface RpcRepository extends JpaRepository<RpcEnroll,Long>, JpaSpecificationExecutor<RpcEnroll> {
    Optional<RpcEnroll> findByEmail(String email);
    Optional<RpcEnroll> findByEnrollmentId(String enrollmentId);
    Optional<RpcEnroll> findByMobile(String mobile);
    boolean existsByEmail(String email);
    boolean existsByMobile(String mobile);
    boolean existsByRpto_Id(Long rptoId);

    // A customer's own paid bookings. Bookings from before user_id existed are found by the account email.
    @Query("""
        SELECT e
        FROM RpcEnroll e
        WHERE e.paymentStatus = :paid
          AND (e.userId = :userId OR (e.userId IS NULL AND LOWER(e.email) = LOWER(:email)))
        ORDER BY e.createdAt DESC
    """)
    List<RpcEnroll> findMyPaid(@Param("userId") Long userId, @Param("email") String email, @Param("paid") PaymentStatus paid);
    List<RpcEnroll> findByUserIdOrderByCreatedAtDesc(Long userId);

    /** Bookings with an RPC certificate, matched to the app account the same way as findMyPaid. */
    @Query("""
        SELECT e
        FROM RpcEnroll e
        WHERE e.certificateKey IS NOT NULL
          AND (e.userId = :userId OR (e.userId IS NULL AND LOWER(e.email) = LOWER(:email)))
        ORDER BY e.certificateAddedAt DESC
    """)
    List<RpcEnroll> findCertified(@Param("userId") Long userId, @Param("email") String email);
    List<RpcEnroll> findTop10ByOrderByCreatedAtDesc();
    List<RpcEnroll> findByEnrollmentIdIn(List<String>  enrollmentIds);
    // Used when an admin adds a walk-in student: skip rejected/dropped records
    boolean existsByMobileAndStatusNotIn(String mobile, Collection<EnrollmentStatus> statuses);
    List<RpcEnroll> findByBatchSlot_IdOrderByCreatedAtAsc(Long slotId);

    List<RpcEnroll> findByPaymentStatusAndBatchSlotIsNullOrderByCreatedAtAsc(PaymentStatus paymentStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM RpcEnroll e WHERE e.id = :id")
    Optional<RpcEnroll> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM RpcEnroll e WHERE e.enrollmentId = :enrollmentId")
    Optional<RpcEnroll> findByEnrollmentIdForUpdate(@Param("enrollmentId") String enrollmentId);

    // Seats that were only held (not paid) and are older than the cut-off
    @Query("""
        SELECT e.id
        FROM RpcEnroll e
        WHERE e.batchSlot IS NOT NULL
          AND e.paymentStatus <> :paid
          AND e.slotReservedAt < :cutoff
    """)
    List<Long> findExpiredHoldIds(
            @Param("paid") PaymentStatus paid,
            @Param("cutoff") LocalDateTime cutoff
    );

    // Admin dashboard: find a student (without a batch) to add manually
    @Query("""
        SELECT e
        FROM RpcEnroll e
        WHERE e.batchSlot IS NULL
          AND e.status NOT IN :excluded
          AND (
                LOWER(e.username) LIKE LOWER(CONCAT('%', :q, '%'))
             OR LOWER(e.email) LIKE LOWER(CONCAT('%', :q, '%'))
             OR LOWER(e.enrollmentId) LIKE LOWER(CONCAT('%', :q, '%'))
             OR e.mobile LIKE CONCAT('%', :q, '%')
          )
        ORDER BY e.createdAt DESC
    """)
    List<RpcEnroll> searchAssignable(
            @Param("q") String q,
            @Param("excluded") Collection<EnrollmentStatus> excluded,
            Pageable pageable
    );
}