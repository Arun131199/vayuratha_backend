package com.vayurathaEcom.vayuecom.repository.repair;

import com.vayurathaEcom.vayuecom.enitity.repairs.DroneRepairRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DroneRepairRequestRepository extends JpaRepository<DroneRepairRequest,Long> {
    List<DroneRepairRequest> findAllByOrderByCreatedAtDesc();
    List<DroneRepairRequest> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<DroneRepairRequest> findByAssignedToUserIdOrderByCreatedAtDesc(Long assignedToUserId);
}
