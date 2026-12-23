package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.*;
import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import com.vayurathaEcom.vayuecom.service.pilot.PilotNotificationService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Who hears about a new job, and what a reminder says. No database needed. */
class PilotJobPushTest {

    private final ExpoPushService push = mock(ExpoPushService.class);
    private final PilotRepository pilots = mock(PilotRepository.class);
    private final PilotJobRepository jobs = mock(PilotJobRepository.class);
    private final PilotJobDeclineRepository declines = mock(PilotJobDeclineRepository.class);
    private final PilotDayOffRepository daysOff = mock(PilotDayOffRepository.class);
    private final PilotNotificationService service =
            new PilotNotificationService(push, mock(UserRepository.class), pilots, jobs, declines, daysOff);

    private static Pilot pilot(long id) {
        return Pilot.builder().id(id).pushToken("t" + id).specialities(List.of(ServiceEntity.builder().id(7L).build())).build();
    }

    private static ServiceEnrollment job(long id, Long pilotId, String slot) {
        return ServiceEnrollment.builder().id(id).serviceId(7L).serviceName("Spray").paymentStatus("PAID").address("Farm, Salem")
                .bookingDate("18 December 2026").slotTime(slot).assignedPilotId(pilotId)
                .pilotJobStatus(pilotId == null ? null : PilotJobStatus.ASSIGNED).build();
    }

    @Test
    void busyPilotsAndPilotsWhoSaidNoAreLeftOut() {
        when(pilots.findAllWithSpecialitiesByStatus(any())).thenReturn(List.of(pilot(1), pilot(2), pilot(3), pilot(4)));
        when(daysOff.findPilotIdsByDay(any())).thenReturn(Set.of(4L));
        when(declines.findPilotIdsByEnrollmentId(50L)).thenReturn(Set.of(1L));
        when(jobs.findByPilotJobStatusIn(any())).thenReturn(List.of(job(40, 2L, "07:00 AM"), job(41, 3L, "04:30 PM")));
        service.pilotsNewJob(job(50, null, "07:00 AM"));
        verify(push).sendPushNotification(eq("t3"), anyString(), anyString(), any());
        verifyNoMoreInteractions(push);
    }

    @Test
    void reminderOpensTheJob() {
        when(pilots.findById(3L)).thenReturn(Optional.of(pilot(3)));
        service.pilotJobReminder(job(41, 3L, "04:30 PM"), true);
        verify(push).sendPushNotification(eq("t3"), contains("04:30 PM"), contains("Salem"),
                eq(Map.of("type", "JOB_REMINDER", "jobId", 41L)));
    }
}
