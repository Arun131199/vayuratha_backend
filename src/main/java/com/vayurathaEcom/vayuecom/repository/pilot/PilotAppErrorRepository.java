package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotAppError;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PilotAppErrorRepository extends JpaRepository<PilotAppError, Long> {

    long countByPilotIdAndCreatedAtAfter(Long pilotId, LocalDateTime after);

    List<PilotAppError> findTop500ByOrderByIdDesc();

    @Modifying
    @Query("delete from PilotAppError e where e.createdAt < :before")
    void deleteOlderThan(@Param("before") LocalDateTime before);

    @Modifying(flushAutomatically = true)
    @Query("delete from PilotAppError e where e.pilotId = :pilotId")
    void deleteByPilotId(@Param("pilotId") Long pilotId);
}
