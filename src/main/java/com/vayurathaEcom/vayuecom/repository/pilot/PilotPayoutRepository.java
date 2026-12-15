package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayout;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PilotPayoutRepository extends JpaRepository<PilotPayout, Long> {

    List<PilotPayout> findByPilotIdOrderByCreatedAtDesc(Long pilotId);

    List<PilotPayout> findByStatus(PilotPayout.Status status);

    List<PilotPayout> findTop200ByOrderByCreatedAtDesc();

    List<PilotPayout> findTop200ByStatusOrderByCreatedAtDesc(PilotPayout.Status status);
}