package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.Availability;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotDayOff;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotDayOffRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.service.booking.BookingRescheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** The days and hours a pilot works. Jobs outside them are not offered. */
@Service
@RequiredArgsConstructor
public class PilotAvailabilityService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final int MAX_DAYS_AHEAD = 90;

    private final PilotRepository pilotRepository;
    private final PilotDayOffRepository dayOffRepository;
    private final PilotJobRepository jobRepository;

    @Transactional(readOnly = true)
    public Availability get(Long pilotId) {
        Pilot p = pilotRepository.findById(pilotId).orElseThrow(PilotAvailabilityService::unknown);
        LocalDate today = LocalDate.now(IST);
        return new Availability(p.getWorkFrom(), p.getWorkTo(),
                dayOffRepository.findDays(pilotId).stream().filter(d -> !d.isBefore(today)).sorted().toList());
    }

    @Transactional
    public Availability save(Long pilotId, Availability req) {
        Pilot p = pilotRepository.findByIdForUpdate(pilotId).orElseThrow(PilotAvailabilityService::unknown);
        LocalTime from = req.workFrom(), to = req.workTo();
        if ((from == null) != (to == null)) throw bad("Choose both a start and an end time");
        if (from != null && !from.isBefore(to)) throw bad("The end time must be after the start time");

        LocalDate today = LocalDate.now(IST);
        Set<LocalDate> days = new TreeSet<>();
        for (LocalDate d : req.daysOff() == null ? List.<LocalDate>of() : req.daysOff()) {
            if (d == null || d.isBefore(today)) continue;
            if (d.isAfter(today.plusDays(MAX_DAYS_AHEAD))) throw bad("You can mark leave up to " + MAX_DAYS_AHEAD + " days ahead");
            days.add(d);
        }
        for (ServiceEnrollment job : jobRepository.findByAssignedPilotIdOrderByCreatedAtDesc(pilotId)) {
            if (job.getPilotJobStatus() == null || !PilotJobService.ACTIVE.contains(job.getPilotJobStatus())) continue;
            if (days.contains(PilotJobService.parseDate(job.getBookingDate()))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have a job (" + job.getServiceEnrollmentId() + ") on "
                        + job.getBookingDate() + ". Finish or cancel it before you take leave that day");
            }
        }

        p.setWorkFrom(from);
        p.setWorkTo(to);
        pilotRepository.save(p);
        dayOffRepository.deleteByPilotId(pilotId);
        dayOffRepository.saveAll(days.stream().map(d -> PilotDayOff.builder().pilotId(pilotId).day(d).build()).toList());
        return new Availability(from, to, List.copyOf(days));
    }

    /** Is this job inside the pilot's hours? A slot we cannot read is offered to everyone. */
    static boolean inHours(Pilot p, ServiceEnrollment job) {
        if (p.getWorkFrom() == null || p.getWorkTo() == null) return true;
        LocalDateTime start = BookingRescheduleService.slotStart(job);
        return start == null || (!start.toLocalTime().isBefore(p.getWorkFrom()) && start.toLocalTime().isBefore(p.getWorkTo()));
    }

    private static ResponseStatusException unknown() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Partner account not found");
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
