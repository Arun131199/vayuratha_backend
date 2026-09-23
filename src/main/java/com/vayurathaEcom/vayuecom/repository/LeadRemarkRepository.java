package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.LeadRemark;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LeadRemarkRepository extends JpaRepository<LeadRemark, Long> {
    List<LeadRemark> findByLeadTypeAndEntityIdOrderByCreatedAtDesc(LeadType leadType, Long entityId);
}