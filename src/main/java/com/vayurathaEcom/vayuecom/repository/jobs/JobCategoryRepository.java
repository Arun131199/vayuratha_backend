package com.vayurathaEcom.vayuecom.repository.jobs;

import com.vayurathaEcom.vayuecom.enitity.jobs.JobCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JobCategoryRepository extends JpaRepository<JobCategory, Long> {
    Optional<JobCategory> findByNameIgnoreCase(String name);
}
