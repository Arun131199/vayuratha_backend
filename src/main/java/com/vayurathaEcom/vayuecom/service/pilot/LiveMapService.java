package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.service.booking.BookingRescheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

/** Dashboard > Live Map: where the pilots are, today's jobs, and jobs the pilot has not reached in time. */
@Service
@RequiredArgsConstructor
public class LiveMapService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    /** A pilot this late to tap Arrived is reported. */
    private static final int LATE_AFTER_MINUTES = 10;
    private static final int LATE_FOR_DAYS = 3;

    private final PilotRepository pilots;
    private final PilotJobRepository jobs;

    public record LivePilot(Long id, String name, String mobile, String city, boolean online, Double lat, Double lng,
                            Instant locationAt, String job) {}

    /** lateMinutes is null when the job is not late. */
    public record LiveJob(Long id, String code, String service, String customer, String customerMobile, String address, String slot,
                          Double lat, Double lng, Long pilotId, String pilotName, String pilotMobile, PilotJobStatus status, Long lateMinutes) {}

    public record LiveMap(List<LivePilot> pilots, List<LiveJob> jobs) {}

    @Transactional(readOnly = true)
    public LiveMap load() {
        LocalDateTime now = LocalDateTime.now(IST);
        List<ServiceEnrollment> active = jobs.findByPilotJobStatusIn(PilotJobService.ACTIVE).stream()
                .filter(LiveMapService::open).toList();
        List<LiveJob> shown = active.stream()
                .filter(e -> now.toLocalDate().equals(PilotJobService.parseDate(e.getBookingDate()))
                        || e.getPilotJobStatus() != PilotJobStatus.ASSIGNED || lateMinutes(e, now) != null)
                .sorted(Comparator.comparing((ServiceEnrollment e) -> lateMinutes(e, now) == null)
                        .thenComparing(BookingRescheduleService::slotStart, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(e -> new LiveJob(e.getId(), e.getServiceEnrollmentId(), e.getServiceName(), e.getFullName(), e.getMobileNumber(),
                        e.getAddress(), e.getSlotTime(), e.getSiteLat(), e.getSiteLng(), e.getAssignedPilotId(), e.getAssignedPilotName(),
                        e.getAssignedPilotPhone(), e.getPilotJobStatus(), lateMinutes(e, now)))
                .toList();

        Map<Long, String> working = new HashMap<>();
        active.stream().filter(e -> e.getPilotJobStatus() != PilotJobStatus.ASSIGNED)
                .forEach(e -> working.put(e.getAssignedPilotId(), e.getServiceEnrollmentId()));
        Set<Long> withJob = new HashSet<>();
        shown.forEach(j -> withJob.add(j.pilotId()));
        List<LivePilot> people = pilots.findAllWithSpecialitiesByStatus(PilotStatus.APPROVED).stream()
                .filter(p -> Boolean.TRUE.equals(p.getOnline()) || withJob.contains(p.getId()))
                .sorted(Comparator.comparing(Pilot::getFullName, String.CASE_INSENSITIVE_ORDER))
                .map(p -> new LivePilot(p.getId(), p.getFullName(), p.getMobile(), p.getCity(), Boolean.TRUE.equals(p.getOnline()),
                        p.getLat(), p.getLng(),
                        p.getLocationUpdatedAt() == null ? null : p.getLocationUpdatedAt().atZone(ZoneId.systemDefault()).toInstant(),
                        working.get(p.getId())))
                .toList();
        return new LiveMap(people, shown);
    }

    @Transactional(readOnly = true)
    public long lateJobs() {
        LocalDateTime now = LocalDateTime.now(IST);
        return jobs.findByPilotJobStatusIn(EnumSet.of(PilotJobStatus.ASSIGNED)).stream()
                .filter(LiveMapService::open).filter(e -> lateMinutes(e, now) != null).count();
    }

    private static boolean open(ServiceEnrollment e) {
        return e.getCancelledAt() == null && !PilotJobService.CLOSED.contains(e.getStatus());
    }

    private static Long lateMinutes(ServiceEnrollment e, LocalDateTime now) {
        if (e.getPilotJobStatus() != PilotJobStatus.ASSIGNED) return null;
        LocalDateTime start = BookingRescheduleService.slotStart(e);
        if (start == null || start.isBefore(now.minusDays(LATE_FOR_DAYS))) return null;
        long minutes = Duration.between(start, now).toMinutes();
        return minutes >= LATE_AFTER_MINUTES ? minutes : null;
    }
}
