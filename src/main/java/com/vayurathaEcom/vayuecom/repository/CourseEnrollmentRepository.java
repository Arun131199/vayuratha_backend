package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.CourseEnrollment;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseEnrollmentRepository  extends JpaRepository<CourseEnrollment, Long>,JpaSpecificationExecutor<CourseEnrollment> {

    boolean existsByUserIdAndCourseId(Long userId, Long courseId);
    Optional<CourseEnrollment> findByUserIdAndCourseId(Long userId, Long courseId);
    List<CourseEnrollment> findByUserId(Long userId);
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
}
