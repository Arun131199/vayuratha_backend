package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.ArchivedRecord;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ArchivedRecordRepository extends JpaRepository<ArchivedRecord, Long> {
    List<ArchivedRecord> findByLeadType(LeadType leadType);
    Optional<ArchivedRecord> findByLeadTypeAndEntityId(LeadType leadType, Long entityId);
    void deleteByLeadTypeAndEntityId(LeadType leadType, Long entityId);
}