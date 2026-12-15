package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.Student;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentRepository extends JpaRepository<Student, Long> {
    boolean existsByEmail(String email);
    boolean existsByStudentId(String studentId);
    List<Student> findByArchivedFalse();
    List<Student> findByArchivedTrue();
    List<Student> findByStudentIdIn(List<String> studentIds);
    long countByProgressPercent(Integer progressPercent);

    @org.springframework.data.jpa.repository.Query(value = "SELECT TO_CHAR(completed_at, 'Mon YYYY') as month, COUNT(*) as cnt " +
            "FROM ecom.students " +
            "WHERE completed_at >= :fromDate " +
            "GROUP BY TO_CHAR(completed_at, 'Mon YYYY'), DATE_TRUNC('month', completed_at) " +
            "ORDER BY DATE_TRUNC('month', completed_at)", nativeQuery = true)
    java.util.List<Object[]> countMonthlyCompletions(@org.springframework.data.repository.query.Param("fromDate") java.time.LocalDateTime fromDate);
}