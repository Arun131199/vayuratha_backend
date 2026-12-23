package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotDayOff;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Set;

public interface PilotDayOffRepository extends JpaRepository<PilotDayOff, Long> {

    @Query("select d.day from PilotDayOff d where d.pilotId = :pilotId")
    Set<LocalDate> findDays(@Param("pilotId") Long pilotId);

    @Query("select d.pilotId from PilotDayOff d where d.day = :day")
    Set<Long> findPilotIdsByDay(@Param("day") LocalDate day);

    @Modifying(flushAutomatically = true)
    @Query("delete from PilotDayOff d where d.pilotId = :pilotId")
    void deleteByPilotId(@Param("pilotId") Long pilotId);
}
