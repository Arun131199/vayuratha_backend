package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotJobDecline;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Set;

public interface PilotJobDeclineRepository extends JpaRepository<PilotJobDecline, Long> {
    boolean existsByPilotIdAndEnrollmentId(Long pilotId, Long enrollmentId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from PilotJobDecline d where d.enrollmentId = :enrollmentId")
    void deleteByEnrollmentId(@Param("enrollmentId") Long enrollmentId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from PilotJobDecline d where d.pilotId = :pilotId")
    void deleteByPilotId(@Param("pilotId") Long pilotId);

    @Query("select d.pilotId from PilotJobDecline d where d.enrollmentId = :enrollmentId")
    Set<Long> findPilotIdsByEnrollmentId(@Param("enrollmentId") Long enrollmentId);

    @Query("select d.enrollmentId from PilotJobDecline d where d.pilotId = :pilotId")
    Set<Long> findEnrollmentIdsByPilotId(@Param("pilotId") Long pilotId);
}
