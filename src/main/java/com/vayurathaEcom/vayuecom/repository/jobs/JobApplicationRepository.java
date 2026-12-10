package com.vayurathaEcom.vayuecom.repository.jobs;

import com.vayurathaEcom.vayuecom.enitity.jobs.JobApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication,Long> {
    boolean existsByJobIdAndUserId(Long jobId, Long userId);
    Optional<JobApplication> findByJobIdAndUserId(Long jobId, Long userId);
    List<JobApplication> findByJobIdOrderByAppliedAtDesc(Long jobId);
    List<JobApplication> findByUserIdOrderByAppliedAtDesc(Long userId);
    long countByJobId(Long jobId);
}
