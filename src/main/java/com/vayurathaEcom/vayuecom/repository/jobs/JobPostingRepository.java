package com.vayurathaEcom.vayuecom.repository.jobs;

import com.vayurathaEcom.vayuecom.enitity.jobs.JobPosting;
import com.vayurathaEcom.vayuecom.enums.jobs.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobPostingRepository extends JpaRepository<JobPosting,Long> {
    List<JobPosting> findAllByOrderByCreatedAtDesc();
    List<JobPosting> findByStatusOrderByCreatedAtDesc(JobStatus status);
    long countByCategory_Id(Long categoryId);
}
