package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotBonusRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PilotBonusRuleRepository extends JpaRepository<PilotBonusRule, Long> {
    List<PilotBonusRule> findAllByOrderByJobs();

    Optional<PilotBonusRule> findByJobs(Integer jobs);
}
