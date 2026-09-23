package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.LeadAssignment;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LeadAssignmentRepository extends JpaRepository<LeadAssignment, Long> {
    Optional<LeadAssignment> findByLeadTypeAndEntityId(LeadType leadType, Long entityId);
    List<LeadAssignment> findByLeadType(LeadType leadType);
    List<LeadAssignment> findByLeadTypeAndAssignedTo_Id(LeadType leadType, Long employeeId);
}