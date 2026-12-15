package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PilotPayoutJobRepository extends JpaRepository<ServiceEnrollment, Long> {
    @Query("""
            select e from ServiceEnrollment e
            where e.assignedPilotId = :pilotId
              and e.jobCompletedAt is not null
              and e.jobCompletedAt < :before
              and e.pilotPayoutId is null
              and e.pilotPayout > 0
            """)
    List<ServiceEnrollment> findUnpaid(@Param("pilotId") Long pilotId, @Param("before") LocalDateTime before);

    @Query("""
            select distinct e.assignedPilotId from ServiceEnrollment e
            where e.assignedPilotId is not null
              and e.jobCompletedAt is not null
              and e.jobCompletedAt < :before
              and e.pilotPayoutId is null
              and e.pilotPayout > 0
            """)
    List<Long> findPilotsWithUnpaid(@Param("before") LocalDateTime before);

    @Query("""
            select e.assignedPilotId, sum(e.pilotPayout), count(e) from ServiceEnrollment e
            where e.assignedPilotId is not null
              and e.jobCompletedAt is not null
              and e.pilotPayoutId is null
              and e.pilotPayout > 0
            group by e.assignedPilotId
            """)
    List<Object[]> unpaidByPilot();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ServiceEnrollment e set e.pilotPayoutId = null where e.pilotPayoutId = :payoutId")
    int release(@Param("payoutId") Long payoutId);
}