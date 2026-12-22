package com.vayurathaEcom.vayuecom.repository.mobiletest;

import com.vayurathaEcom.vayuecom.enitity.MobileTest;
import com.vayurathaEcom.vayuecom.enitity.MobileTest.ExamStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface MobileTestRepository extends JpaRepository<MobileTest, Long> {

    @Query("select t from MobileTest t where t.isArchived = false")
    Page<MobileTest> findActive(Pageable pageable);

    @Query("select t from MobileTest t where t.isArchived = true")
    Page<MobileTest> findArchived(Pageable pageable);

    @Query("""
            select t from MobileTest t
            where t.status = :status
              and t.isArchived = false
              and t.isDefaultForNewUsers = true
              and (t.jobTest is null or t.jobTest = false)
              and (t.startTime is null or t.startTime <= :now)
              and (t.endTime is null or t.endTime >= :now)
            order by t.createdAt desc
            """)
    List<MobileTest> findAvailable(@Param("status") ExamStatus status,
                                   @Param("now") Instant now,
                                   Pageable pageable);
}