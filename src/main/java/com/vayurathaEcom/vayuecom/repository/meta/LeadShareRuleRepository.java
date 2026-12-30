package com.vayurathaEcom.vayuecom.repository.meta;

import com.vayurathaEcom.vayuecom.enitity.meta.LeadShareRule;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadShareRuleRepository extends JpaRepository<LeadShareRule, LeadType> {
}
