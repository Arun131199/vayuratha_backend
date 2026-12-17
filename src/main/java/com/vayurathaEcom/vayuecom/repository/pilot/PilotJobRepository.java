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

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ServiceEnrollment e
               set e.assignedPilotId = :pilotId,
                   e.assignedPilotName = :pilotName,
                   e.assignedPilotPhone = :pilotPhone,
                   e.pilotJobStatus = :jobStatus,
                   e.pilotAssignedAt = :now,
                   e.pilotPayout = :payout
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