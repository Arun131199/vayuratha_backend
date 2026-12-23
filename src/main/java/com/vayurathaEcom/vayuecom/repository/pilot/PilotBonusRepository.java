package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotBonus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface PilotBonusRepository extends JpaRepository<PilotBonus, Long> {

    List<PilotBonus> findByPilotIdOrderByEarnedAtDesc(Long pilotId);

    List<PilotBonus> findByPilotIdAndPayoutIdIsNullAndEarnedAtBefore(Long pilotId, LocalDateTime before);

    boolean existsByPilotIdAndWeekStartAndJobs(Long pilotId, LocalDate weekStart, Integer jobs);

    @Query("select distinct b.pilotId from PilotBonus b where b.payoutId is null and b.earnedAt < :before")
    List<Long> findPilotsWithUnpaid(@Param("before") LocalDateTime before);

    /** pilot id, amount */
    @Query("select b.pilotId, sum(b.amount) from PilotBonus b where b.payoutId is null group by b.pilotId")
    List<Object[]> unpaidByPilot();

    @Query("""
            select count(e) from ServiceEnrollment e
             where e.assignedPilotId = :pilotId
               and e.pilotJobStatus = com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus.COMPLETED
               and e.jobCompletedAt >= :from and e.jobCompletedAt < :to
            """)
    long countJobs(@Param("pilotId") Long pilotId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** The payout failed: these bonuses go into the next one. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PilotBonus b set b.payoutId = null where b.payoutId = :payoutId")
    int release(@Param("payoutId") Long payoutId);
}
