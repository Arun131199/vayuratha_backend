package com.vayurathaEcom.vayuecom.repository.course;

import com.vayurathaEcom.vayuecom.enitity.course.CourseEnrollment;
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
public interface CourseEnrollmentRepository extends JpaRepository<CourseEnrollment, Long>, JpaSpecificationExecutor<CourseEnrollment> {

    boolean existsByUserIdAndCourseId(Long userId, Long courseId);
    Optional<CourseEnrollment> findByUserIdAndCourseId(Long userId, Long courseId);
    List<CourseEnrollment> findByUserId(Long userId);
    List<CourseEnrollment> findByBundleWith(String bookingId);
    List<CourseEnrollment> findByCourseId(Long courseId);
    List<CourseEnrollment> findByUserIdAndStatus(Long userId, EnrollmentStatus status);
    List<CourseEnrollment> findByUserIdAndCertificateUrlIsNotNull(Long userId);
    long countByCourseId(Long courseId);
    Optional<CourseEnrollment> findByEnrollmentId(String enrollmentId);

    @Query(value = "SELECT TO_CHAR(enrolled_at, 'Mon YYYY') as month, COUNT(*) as cnt " +
            "FROM ecom.course_enrollments " +
            "WHERE enrolled_at >= :fromDate " +
            "GROUP BY TO_CHAR(enrolled_at, 'Mon YYYY'), DATE_TRUNC('month', enrolled_at) " +
            "ORDER BY DATE_TRUNC('month', enrolled_at)", nativeQuery = true)
    List<Object[]> countMonthlyEnrollments(@Param("fromDate") java.time.LocalDateTime fromDate);

    // ---------- batch / slot support ----------

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM CourseEnrollment e WHERE e.id = :id")
    Optional<CourseEnrollment> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM CourseEnrollment e WHERE e.enrollmentId = :enrollmentId")
    Optional<CourseEnrollment> findByEnrollmentIdForUpdate(@Param("enrollmentId") String enrollmentId);

    List<CourseEnrollment> findByBatchSlot_IdOrderByEnrolledAtAsc(Long slotId);

    // Paid students of a course who are still waiting for a batch
    @Query("""
        SELECT e
        FROM CourseEnrollment e
        WHERE e.course.id = :courseId
          AND e.paymentStatus = :paid
          AND e.batchSlot IS NULL
          AND e.status NOT IN :excluded
        ORDER BY e.enrolledAt ASC
    """)
    List<CourseEnrollment> findPaidWithoutBatch(
            @Param("courseId") Long courseId,
            @Param("paid") PaymentStatus paid,
            @Param("excluded") Collection<EnrollmentStatus> excluded
    );

    // Seats that were only held (not paid) and are older than the cut-off
    @Query("""
        SELECT e.id
        FROM CourseEnrollment e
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
        FROM CourseEnrollment e
        WHERE e.course.id = :courseId
          AND e.batchSlot IS NULL
          AND e.status NOT IN :excluded
          AND (
                LOWER(e.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
             OR LOWER(e.email) LIKE LOWER(CONCAT('%', :q, '%'))
             OR LOWER(e.enrollmentId) LIKE LOWER(CONCAT('%', :q, '%'))
             OR e.mobile LIKE CONCAT('%', :q, '%')
          )
        ORDER BY e.enrolledAt DESC
    """)
    List<CourseEnrollment> searchAssignable(
            @Param("courseId") Long courseId,
            @Param("q") String q,
            @Param("excluded") Collection<EnrollmentStatus> excluded,
            Pageable pageable
    );
}