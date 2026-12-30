package com.vayurathaEcom.vayuecom.repository.meta;

import com.vayurathaEcom.vayuecom.enitity.meta.MetaLead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MetaLeadRepository extends JpaRepository<MetaLead, Long>, JpaSpecificationExecutor<MetaLead> {
    boolean existsByLeadgenId(String leadgenId);
}
