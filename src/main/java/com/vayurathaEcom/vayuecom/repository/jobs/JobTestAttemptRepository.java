package com.vayurathaEcom.vayuecom.repository.jobs;

import com.vayurathaEcom.vayuecom.enitity.jobs.JobTestAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface JobTestAttemptRepository extends JpaRepository<JobTestAttempt, Long> {
    Optional<JobTestAttempt> findByApplicationId(Long applicationId);

    List<JobTestAttempt> findByApplicationIdIn(Collection<Long> applicationIds);
}
