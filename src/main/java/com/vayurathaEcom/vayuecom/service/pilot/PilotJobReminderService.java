package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.service.booking.BookingRescheduleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** Reminds a pilot of an accepted job: the evening before, and again 2 hours before the slot. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PilotJobReminderService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final int EVENING_FROM = 18;
    private static final int EVENING_TO = 21;
    private static final int SOON_HOURS = 2;
    /** A pilot who accepted just now does not need a reminder yet. */
    private static final int QUIET_AFTER_ACCEPT_MINUTES = 30;

    private final PilotJobRepository jobRepository;
    private final PilotNotificationService notificationService;

    @Scheduled(fixedDelayString = "${pilot.reminder.check-ms:300000}", initialDelay = 90000)
    public void remind() {
        remind(LocalDateTime.now(IST));
    }

    /** @param now the time in India; booking slots are Indian time while the server clock may not be */
    void remind(LocalDateTime now) {
        LocalDateTime acceptedBefore = LocalDateTime.now().minusMinutes(QUIET_AFTER_ACCEPT_MINUTES);
        for (ServiceEnrollment job : jobRepository.findByPilotJobStatusIn(List.of(PilotJobStatus.ASSIGNED))) {
            try {
                LocalDateTime start = BookingRescheduleService.slotStart(job);
                if (start == null || !start.isAfter(now) || job.getCancelledAt() != null) continue;
                if (job.getPilotAssignedAt() != null && job.getPilotAssignedAt().isAfter(acceptedBefore)) continue;

                // Mark first: a reminder that is lost is better than one that repeats every 5 minutes
                if (!start.isAfter(now.plusHours(SOON_HOURS))) {
                    if (jobRepository.markSoonReminder(job.getId(), job.getAssignedPilotId(), now) == 1) {
                        notificationService.pilotJobReminder(job, true);
                    }
                } else if (start.toLocalDate().equals(now.toLocalDate().plusDays(1))
                        && now.getHour() >= EVENING_FROM && now.getHour() < EVENING_TO
                        && jobRepository.markDayReminder(job.getId(), job.getAssignedPilotId(), now) == 1) {
                    notificationService.pilotJobReminder(job, false);
                }
            } catch (Exception e) {
                log.warn("Reminder failed for booking {}: {}", job.getId(), e.getMessage());
            }
        }
    }
}
