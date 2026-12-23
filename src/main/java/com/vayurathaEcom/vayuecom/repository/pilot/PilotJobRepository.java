package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface PilotJobRepository extends JpaRepository<ServiceEnrollment, Long> {
    @Query("""
            select e from ServiceEnrollment e
            where e.assignedPilotId is null
              and e.paymentStatus = 'PAID'
              and e.status not in :closed
              and e.serviceId in :serviceIds
            order by e.createdAt desc
            """)
    List<ServiceEnrollment> findOpenJobs(@Param("serviceIds") Collection<Long> serviceIds,
                                         @Param("closed") Collection<EnrollmentStatus> closed);

    /** Waits for a reschedule or cancel of this booking that is being saved right now. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ServiceEnrollment e where e.id = :id")
    java.util.Optional<ServiceEnrollment> findByIdForUpdate(@Param("id") Long id);

    List<ServiceEnrollment> findByAssignedPilotIdOrderByCreatedAtDesc(Long pilotId);

    List<ServiceEnrollment> findByPilotJobStatusIn(Collection<PilotJobStatus> statuses);

    @org.springframework.transaction.annotation.Transactional
    @Modifying
    @Query("""
            update ServiceEnrollment e set e.pilotDayReminderAt = :now
             where e.id = :id and e.assignedPilotId = :pilotId and e.pilotDayReminderAt is null
            """)
    int markDayReminder(@Param("id") Long id, @Param("pilotId") Long pilotId, @Param("now") LocalDateTime now);

    @org.springframework.transaction.annotation.Transactional
    @Modifying
    @Query("""
            update ServiceEnrollment e set e.pilotSoonReminderAt = :now
             where e.id = :id and e.assignedPilotId = :pilotId and e.pilotSoonReminderAt is null
            """)
    int markSoonReminder(@Param("id") Long id, @Param("pilotId") Long pilotId, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ServiceEnrollment e
               set e.assignedPilotId = :pilotId,
                   e.assignedPilotName = :pilotName,
                   e.assignedPilotPhone = :pilotPhone,
                   e.pilotJobStatus = :jobStatus,
                   e.pilotAssignedAt = :now,
                   e.pilotPayout = :payout,
                   e.pilotArrivedAt = null,
                   e.pilotLat = null,
                   e.pilotLng = null,
                   e.pilotCurrentArea = null,
                   e.pilotLocationUpdatedAt = null,
                   e.pilotDayReminderAt = null,
                   e.pilotSoonReminderAt = null,
                   e.pilotArrivalDistanceM = null,
                   e.pilotArrivalNote = null,
                   e.pilotChecklistAt = null
             where e.id = :id
               and e.assignedPilotId is null
               and e.cancelledAt is null
            """)
    int claim(@Param("id") Long id,
              @Param("pilotId") Long pilotId,
              @Param("pilotName") String pilotName,
              @Param("pilotPhone") String pilotPhone,
              @Param("jobStatus") PilotJobStatus jobStatus,
              @Param("now") LocalDateTime now,
              @Param("payout") BigDecimal payout);
}