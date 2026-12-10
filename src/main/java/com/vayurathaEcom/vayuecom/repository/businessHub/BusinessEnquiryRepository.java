package com.vayurathaEcom.vayuecom.repository.businessHub;

import com.vayurathaEcom.vayuecom.enitity.businessHub.BusinessEnquiry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BusinessEnquiryRepository extends JpaRepository<BusinessEnquiry,Long> {
    List<BusinessEnquiry> findAllByOrderByCreatedAtDesc();
    List<BusinessEnquiry> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<BusinessEnquiry> findByAssignedToUserIdOrderByCreatedAtDesc(Long assignedToUserId);
}
