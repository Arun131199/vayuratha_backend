package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.PilotChoice;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotDayOffRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobDeclineRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.service.activity.ActivityTrail;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Staff give a paid booking to a pilot, or move it to another one, from the dashboard. */
@Service
@RequiredArgsConstructor
public class PilotAssignService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final PilotJobRepository jobs;
    private final PilotRepository pilots;
    private final PilotDayOffRepository daysOff;
    private final PilotJobDeclineRepository declines;
    private final PilotJobPhotoService photos;
    private final PilotJobService jobService;
    private final PilotNotificationService notifications;

    @Transactional(readOnly = true)
    public List<PilotChoice> choices(Long bookingId) {
        ServiceEnrollment job = jobs.findById(bookingId).orElseThrow(PilotAssignService::notFound);
        LocalDate day = PilotJobService.parseDate(job.getBookingDate());
        Set<Long> onLeave = daysOff.findPilotIdsByDay(day);
        Set<Long> saidNo = declines.findPilotIdsByEnrollmentId(job.getId());
        List<ServiceEnrollment> active = jobs.findByPilotJobStatusIn(PilotJobService.ACTIVE);
        return pilots.findAllWithSpecialitiesByStatus(PilotStatus.APPROVED).stream()
                .filter(p -> does(p, job))
                .map(p -> {
                    Double km = distance(p, job);
                    int reach = p.getServiceRadiusKm() == null ? 25 : p.getServiceRadiusKm();
                    List<String> notes = new ArrayList<>();
                    if (onLeave.contains(p.getId())) notes.add("On leave that day");
                    if (!PilotAvailabilityService.inHours(p, job)) notes.add("Outside working hours");
                    if (saidNo.contains(p.getId())) notes.add("Said no to this job");
                    if (km != null && km > reach) notes.add("Outside the " + reach + " km service area");
                    if (!Boolean.TRUE.equals(p.getOnline())) notes.add("Offline now");
                    return new PilotChoice(p.getId(), p.getFullName(), p.getMobile(), p.getCity(), p.getOnline(), p.getRating(),
                            p.getCompletedJobs(), km, notes, clashText(p.getId(), job, active), p.getId().equals(job.getAssignedPilotId()));
                })
                .sorted(Comparator.comparing((PilotChoice c) -> c.blocked() != null)
                        .thenComparing(c -> c.notes().size())
                        .thenComparing(c -> c.distanceKm() == null ? Double.MAX_VALUE : c.distanceKm()))
                .toList();
    }

    @Transactional
    public void assign(Long bookingId, Long pilotId) {
        if (pilotId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a pilot");
        // Same order as when a pilot accepts a job: the pilot first, then the booking
        pilots.findByIdForUpdate(pilotId);
        Pilot pilot = pilots.findById(pilotId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pilot not found"));
        ServiceEnrollment job = jobs.findByIdForUpdate(bookingId).orElseThrow(PilotAssignService::notFound);

        if (!"PAID".equals(job.getPaymentStatus())) throw conflict("This booking is not paid yet");
        if (job.getCancelledAt() != null || PilotJobService.CLOSED.contains(job.getStatus())) throw conflict("This booking is closed");
        PilotJobStatus now = job.getPilotJobStatus();
        if (now == PilotJobStatus.IN_PROGRESS || now == PilotJobStatus.COMPLETED) throw conflict("The work has already started, so the pilot cannot be changed");
        LocalDate day = PilotJobService.parseDate(job.getBookingDate());
        if (day != null && day.isBefore(LocalDate.now(IST))) throw conflict("The booking date is over. Change the date first");
        if (pilot.getStatus() != PilotStatus.APPROVED) throw conflict("This pilot is not approved");
        if (!does(pilot, job)) throw conflict("This pilot does not do " + job.getServiceName());
        if (pilotId.equals(job.getAssignedPilotId())) throw conflict("This pilot already has this booking");
        String clash = clashText(pilotId, job, jobs.findByPilotJobStatusIn(PilotJobService.ACTIVE));
        if (clash != null) throw conflict(clash);

        Long oldId = job.getAssignedPilotId();
        String oldName = job.getAssignedPilotName();
        if (oldId != null) {
            photos.removeAll(oldId, bookingId);
            PilotJobService.clearPilot(job);
            jobs.saveAndFlush(job);
        }
        if (jobs.claim(bookingId, pilotId, pilot.getFullName(), pilot.getMobile(), PilotJobStatus.ASSIGNED,
                LocalDateTime.now(), jobService.payoutFor(job)) == 0) {
            throw conflict("Another pilot has just accepted this booking. Please refresh");
        }

        ServiceEnrollment assigned = jobs.findById(bookingId).orElseThrow();
        ActivityTrail.target(assigned.getServiceEnrollmentId());
        ActivityTrail.change("Pilot", oldName, pilot.getFullName());
        if (oldId != null) pilots.findById(oldId).ifPresent(p -> notifications.pilotJobMoved(p, assigned));
        notifications.pilotJobAssigned(pilot, assigned);
        notifications.customerPilotAssigned(assigned);
    }

    private static boolean does(Pilot p, ServiceEnrollment job) {
        return p.getSpecialities().stream().anyMatch(s -> Objects.equals(s.getId(), job.getServiceId()));
    }

    private static String clashText(Long pilotId, ServiceEnrollment job, List<ServiceEnrollment> active) {
        return active.stream()
                .filter(a -> pilotId.equals(a.getAssignedPilotId()) && a.getId() != job.getId() && PilotJobService.clash(a, job))
                .findFirst().map(a -> "Has job " + a.getServiceEnrollmentId() + " at " + a.getSlotTime() + " that day").orElse(null);
    }

    private static Double distance(Pilot p, ServiceEnrollment job) {
        if (p.getLat() == null || p.getLng() == null || job.getSiteLat() == null || job.getSiteLng() == null) return null;
        return Math.round(PilotService.distanceKm(p.getLat(), p.getLng(), job.getSiteLat(), job.getSiteLng()) * 10) / 10.0;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
