package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotJobCancellation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PilotJobCancellationRepository extends JpaRepository<PilotJobCancellation, Long> {

    List<PilotJobCancellation> findByPilotIdOrderByCreatedAtDesc(Long pilotId);

    @Modifying
    @Query("delete from PilotJobCancellation c where c.pilotId = :pilotId")
    void deleteByPilotId(@Param("pilotId") Long pilotId);
}
