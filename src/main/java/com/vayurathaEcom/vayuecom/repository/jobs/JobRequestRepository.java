package com.vayurathaEcom.vayuecom.repository.jobs;

import com.vayurathaEcom.vayuecom.enitity.jobs.JobRequest;
import com.vayurathaEcom.vayuecom.enums.jobs.JobRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobRequestRepository extends JpaRepository<JobRequest, Long> {
    List<JobRequest> findAllByOrderByCreatedAtDesc();
    long countByUserIdAndStatus(Long userId, JobRequestStatus status);
}
