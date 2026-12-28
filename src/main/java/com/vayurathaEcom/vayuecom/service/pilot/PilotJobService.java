package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotJobCancellation;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotJobDecline;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.JobPhotoStage;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotBonusRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotDayOffRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobCancellationRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobDeclineRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.service.booking.BookingRescheduleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PilotJobService {
    static final List<EnrollmentStatus> CLOSED =
            List.of(EnrollmentStatus.REJECTED, EnrollmentStatus.DROPPED, EnrollmentStatus.COMPLETED, EnrollmentStatus.CANCELLED);
    static final Set<PilotJobStatus> ACTIVE =
            EnumSet.of(PilotJobStatus.ASSIGNED, PilotJobStatus.ARRIVED, PilotJobStatus.IN_PROGRESS);
    /** Two jobs must start at least this far apart. The app's own slots are 2.5 hours apart or more. */
    private static final Duration JOB_GAP = Duration.ofHours(2);
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    /** Must match the reasons listed in the pilot app (CancelJobSheet). */
    private static final Map<String, String> CANCEL_REASONS = Map.of(
            "UNWELL", "Not feeling well",
            "DRONE_ISSUE", "Drone or battery problem",
            "TOO_FAR", "Too far to reach in time",
            "WEATHER", "Bad weather",
            "EMERGENCY", "Personal emergency",
            "OTHER", "Other");
    /** Must match the items in the pilot app (job screen). */
    private static final Set<String> CHECKLIST = Set.of("BATTERY", "PROPELLER", "WEATHER", "AIRSPACE");
    private static final int ARRIVED_WITHIN_METRES = 500;
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final BigDecimal GST_FACTOR = new BigDecimal("1.18");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH), // the customer app: 18 December 2026
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH));

    private final PilotRepository pilotRepository;
    private final PilotJobRepository jobRepository;
    private final PilotJobDeclineRepository declineRepository;
    private final PilotJobCancellationRepository cancellationRepository;
    private final PilotDayOffRepository dayOffRepository;
    private final PilotJobPhotoService photoService;
    private final PilotBonusService bonusService;
    private final PilotBonusRepository bonusRepository;
    private final PilotNotificationService notificationService;
    private final JobWeatherService weatherService;

    @Value("${pilot.payout-percent:80}")
    private int payoutPercent;

    @Transactional(readOnly = true)
    public Dashboard dashboard(Long pilotId) {
        Pilot p = loadPilot(pilotId);
        List<ServiceEnrollment> mine = jobRepository.findByAssignedPilotIdOrderByCreatedAtDesc(pilotId);
        LocalDate today = LocalDate.now();

        int todayJobs = (int) mine.stream()
                .filter(e -> e.getPilotJobStatus() != PilotJobStatus.CANCELLED)
                .filter(e -> today.equals(parseDate(e.getBookingDate()))
                        || (e.getJobCompletedAt() != null && e.getJobCompletedAt().toLocalDate().equals(today)))
                .count();
        BigDecimal todayEarnings = sumPayout(mine.stream()
                .filter(e -> e.getPilotJobStatus() == PilotJobStatus.COMPLETED && e.getJobCompletedAt() != null
                        && e.getJobCompletedAt().toLocalDate().equals(today)).toList()).add(bonusSince(pilotId, today));

        JobCard next = mine.stream()
                .filter(e -> isActive(e.getPilotJobStatus()))
                .min(Comparator.comparing((ServiceEnrollment e) -> Optional.ofNullable(parseDate(e.getBookingDate())).orElse(LocalDate.MAX))
                        .thenComparing(e -> Optional.ofNullable(e.getPilotAssignedAt()).orElse(LocalDateTime.MAX)))
                .map(e -> toCard(e, p)).orElse(null);

        List<JobCard> available = p.getStatus() == PilotStatus.APPROVED && Boolean.TRUE.equals(p.getOnline())
                ? availableJobs(p) : List.of();

        return new Dashboard(p.getFullName(), p.getOnline(), p.getStatus(), todayJobs, todayEarnings, next, available);
    }

    @Transactional(readOnly = true)
    public List<JobCard> available(Long pilotId) {
        Pilot p = loadPilot(pilotId);
        requireApproved(p);
        if (!Boolean.TRUE.equals(p.getOnline())) return List.of();
        return availableJobs(p);
    }

    @Transactional(readOnly = true)
    public List<JobCard> myJobs(Long pilotId, String scope) {
        Pilot p = loadPilot(pilotId);
        return jobRepository.findByAssignedPilotIdOrderByCreatedAtDesc(pilotId).stream()
                .filter(e -> switch (scope == null ? "all" : scope.toLowerCase()) {
                    case "active" -> isActive(e.getPilotJobStatus());
                    case "completed" -> e.getPilotJobStatus() == PilotJobStatus.COMPLETED;
                    default -> true;
                })
                .map(e -> toCard(e, p)).toList();
    }

    @Transactional(readOnly = true)
    public Earnings earnings(Long pilotId) {
        Pilot p = loadPilot(pilotId);
        List<ServiceEnrollment> done = jobRepository.findByAssignedPilotIdOrderByCreatedAtDesc(pilotId).stream()
                .filter(e -> e.getPilotJobStatus() == PilotJobStatus.COMPLETED && e.getJobCompletedAt() != null)
                .sorted(Comparator.comparing(ServiceEnrollment::getJobCompletedAt).reversed())
                .toList();
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate monthStart = today.withDayOfMonth(1);
        return new Earnings(
                sumPayout(done.stream().filter(e -> !e.getJobCompletedAt().toLocalDate().isBefore(today)).toList()).add(bonusSince(pilotId, today)),
                sumPayout(done.stream().filter(e -> !e.getJobCompletedAt().toLocalDate().isBefore(weekStart)).toList()).add(bonusSince(pilotId, weekStart)),
                sumPayout(done.stream().filter(e -> !e.getJobCompletedAt().toLocalDate().isBefore(monthStart)).toList()).add(bonusSince(pilotId, monthStart)),
                sumPayout(done).add(bonusSince(pilotId, LocalDate.MIN)),
                done.size(),
                done.stream().limit(30).map(e -> toCard(e, p)).toList(),
                bonusService.view(pilotId));
    }

    private BigDecimal bonusSince(Long pilotId, LocalDate day) {
        return bonusRepository.findByPilotIdOrderByEarnedAtDesc(pilotId).stream()
                .filter(b -> !b.getEarnedAt().toLocalDate().isBefore(day))
                .map(com.vayurathaEcom.vayuecom.enitity.pilot.PilotBonus::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional(readOnly = true)
    public JobDetail detail(Long pilotId, Long jobId) {
        Pilot p = loadPilot(pilotId);
        return toDetail(loadMyJob(pilotId, jobId), p);
    }

    /** Not in a transaction: Google may take some seconds. */
    public JobWeather weather(Long pilotId, Long jobId, String lang) {
        return weatherService.forJob(loadMyJob(pilotId, jobId), lang);
    }

    @Transactional
    public JobDetail accept(Long pilotId, Long jobId) {
        pilotRepository.findByIdForUpdate(pilotId);
        Pilot p = loadPilot(pilotId);
        requireApproved(p);
        if (!Boolean.TRUE.equals(p.getOnline())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Go online to accept jobs");

        ServiceEnrollment e = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        if (!isOpenFor(e, p)) throw new ResponseStatusException(HttpStatus.CONFLICT, "This job is no longer available");
        if (dayOffRepository.findDays(pilotId).contains(parseDate(e.getBookingDate())) || !PilotAvailabilityService.inHours(p, e)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This job is on your leave day or outside your working hours");
        }
        activeJobs(pilotId).stream().filter(mine -> clash(mine, e)).findFirst().ifPresent(mine -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have a job (" + mine.getServiceEnrollmentId()
                    + ") on " + mine.getBookingDate() + " at " + mine.getSlotTime() + ", too close to this one");
        });

        int updated = jobRepository.claim(jobId, pilotId, p.getFullName(), p.getMobile(),
                PilotJobStatus.ASSIGNED, LocalDateTime.now(), payoutFor(e));
        if (updated == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Another pilot already accepted this job");

        log.info("Pilot {} accepted job {}", pilotId, e.getServiceEnrollmentId());
        ServiceEnrollment accepted = jobRepository.findById(jobId).orElseThrow();
        notificationService.customerPilotAssigned(accepted);
        return toDetail(accepted, p);
    }

    @Transactional
    public void decline(Long pilotId, Long jobId) {
        loadPilot(pilotId);
        if (!declineRepository.existsByPilotIdAndEnrollmentId(pilotId, jobId)) {
            declineRepository.save(PilotJobDecline.builder().pilotId(pilotId).enrollmentId(jobId).build());
        }
    }

    /** The pilot gives an accepted job back before it starts. The booking opens to the other pilots again. */
    @Transactional
    public void cancelByPilot(Long pilotId, Long jobId, CancelJobRequest req) {
        loadPilot(pilotId);
        jobRepository.findByIdForUpdate(jobId);
        ServiceEnrollment e = loadMyJob(pilotId, jobId);
        String code = req == null || req.reason() == null ? "" : req.reason().trim().toUpperCase(Locale.ENGLISH);
        String label = CANCEL_REASONS.get(code);
        if (label == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a reason for cancelling");
        String comment = req.comment() == null ? "" : req.comment().trim();
        if (code.equals("OTHER") && comment.length() < 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please tell us why you are cancelling");
        }
        if (comment.length() > 400) comment = comment.substring(0, 400);

        if (e.getPilotJobStatus() == PilotJobStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This job has already started. Call support if you cannot finish it");
        }
        if (e.getPilotJobStatus() != PilotJobStatus.ASSIGNED && e.getPilotJobStatus() != PilotJobStatus.ARRIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This job can no longer be cancelled");
        }

        cancellationRepository.save(PilotJobCancellation.builder().pilotId(pilotId).enrollmentId(jobId)
                .bookingCode(e.getServiceEnrollmentId()).serviceName(e.getServiceName())
                .bookingDate(e.getBookingDate()).slotTime(e.getSlotTime())
                .reason(comment.isEmpty() ? label : label + ": " + comment).build());
        photoService.removeAll(pilotId, jobId);
        decline(pilotId, jobId); // do not offer it to the same pilot again

        clearPilot(e);
        jobRepository.save(e);
        log.info("Pilot {} cancelled job {} ({})", pilotId, e.getServiceEnrollmentId(), code);

        notificationService.customerPilotCancelled(e);
        LocalDateTime start = BookingRescheduleService.slotStart(e);
        if (start == null || start.isAfter(LocalDateTime.now(IST))) notificationService.pilotsNewJob(e);
    }

    /** The booking has no pilot again. */
    static void clearPilot(ServiceEnrollment e) {
        e.setAssignedPilotId(null);
        e.setAssignedPilotName(null);
        e.setAssignedPilotPhone(null);
        e.setPilotJobStatus(null);
        e.setPilotPayout(null);
        e.setPilotAssignedAt(null);
        e.setPilotArrivedAt(null);
        e.setPilotLat(null);
        e.setPilotLng(null);
        e.setPilotCurrentArea(null);
        e.setPilotLocationUpdatedAt(null);
        e.setStartOtpAttempts(0);
    }

    private List<ServiceEnrollment> activeJobs(Long pilotId) {
        return jobRepository.findByAssignedPilotIdOrderByCreatedAtDesc(pilotId).stream()
                .filter(e -> isActive(e.getPilotJobStatus())).toList();
    }

    /** One pilot cannot do both: they start less than {@link #JOB_GAP} apart. */
    static boolean clash(ServiceEnrollment a, ServiceEnrollment b) {
        LocalDateTime x = BookingRescheduleService.slotStart(a);
        LocalDateTime y = BookingRescheduleService.slotStart(b);
        if (x != null && y != null) return Duration.between(x, y).abs().compareTo(JOB_GAP) < 0;
        LocalDate day = parseDate(a.getBookingDate()); // a slot typed by hand: compare it as text
        return day != null && day.equals(parseDate(b.getBookingDate())) && a.getSlotTime() != null
                && b.getSlotTime() != null && a.getSlotTime().trim().equalsIgnoreCase(b.getSlotTime().trim());
    }

    static Set<Long> pilotsBusyAt(ServiceEnrollment job, List<ServiceEnrollment> active) {
        return active.stream().filter(a -> a.getAssignedPilotId() != null && clash(a, job))
                .map(ServiceEnrollment::getAssignedPilotId).collect(Collectors.toSet());
    }

    @Transactional
    public JobDetail arrived(Long pilotId, Long jobId, ArrivedRequest req, boolean needsProof) {
        jobRepository.findByIdForUpdate(jobId);
        Pilot p = loadPilot(pilotId);
        ServiceEnrollment e = loadMyJob(pilotId, jobId);
        if (e.getPilotJobStatus() != PilotJobStatus.ASSIGNED) throw new ResponseStatusException(HttpStatus.CONFLICT, "Job is not in assigned state");
        Double lat = req == null ? null : req.lat(), lng = req == null ? null : req.lng();
        boolean located = lat != null && lng != null && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
        String reason = req == null || req.reason() == null ? "" : req.reason().trim();
        if (reason.length() > 400) reason = reason.substring(0, 400);
        Integer metres = located && e.getSiteLat() != null && e.getSiteLng() != null
                ? (int) Math.round(PilotService.distanceKm(lat, lng, e.getSiteLat(), e.getSiteLng()) * 1000) : null;
        if (needsProof && reason.length() < 5 && e.getSiteLat() != null && e.getSiteLng() != null) {
            // 422 tells the app to ask for the reason
            if (metres == null) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "We could not check your location. Tell us how you know you are at the site");
            if (metres > ARRIVED_WITHIN_METRES) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "You are about " + distanceText(metres) + " from the site. Tell us why you are marking arrived");
        }
        e.setPilotArrivalDistanceM(metres);
        e.setPilotArrivalNote(reason.isEmpty() ? null : reason);
        e.setPilotJobStatus(PilotJobStatus.ARRIVED);
        e.setPilotArrivedAt(LocalDateTime.now());
        ServiceEnrollment saved = jobRepository.save(e);
        notificationService.customerPilotArrived(saved);
        return toDetail(saved, p);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public JobDetail start(Long pilotId, Long jobId, StartJobRequest req, boolean needsProof) {
        String otp = req.otp();
        jobRepository.findByIdForUpdate(jobId);
        Pilot p = loadPilot(pilotId);
        ServiceEnrollment e = loadMyJob(pilotId, jobId);
        if (e.getPilotJobStatus() != PilotJobStatus.ASSIGNED && e.getPilotJobStatus() != PilotJobStatus.ARRIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Job already started or closed");
        }
        boolean checked = req.checklist() != null && new HashSet<>(req.checklist()).containsAll(CHECKLIST);
        if (needsProof) {
            if (e.getPilotJobStatus() != PilotJobStatus.ARRIVED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Mark that you have arrived first");
            }
            if (!photoService.has(pilotId, jobId, JobPhotoStage.BEFORE)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Add a photo of the site before you start");
            }
            if (!checked) throw new ResponseStatusException(HttpStatus.CONFLICT, "Finish the safety checklist before you start");
        }
        int attempts = e.getStartOtpAttempts() == null ? 0 : e.getStartOtpAttempts();
        if (attempts >= MAX_OTP_ATTEMPTS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many wrong OTPs. Contact Vayuratha support to start this job");
        }
        String given = otp == null ? "" : otp.trim();
        String expected = e.getStartJobOtp() == null ? "" : e.getStartJobOtp().trim();
        if (expected.isEmpty() || !MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8))) {
            e.setStartOtpAttempts(attempts + 1);
            jobRepository.save(e);
            int left = MAX_OTP_ATTEMPTS - attempts - 1;
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    left > 0 ? "Incorrect OTP. " + left + " attempt" + (left == 1 ? "" : "s") + " left" : "Incorrect OTP. Job locked, contact support");
        }
        if (checked) e.setPilotChecklistAt(LocalDateTime.now());
        e.setPilotJobStatus(PilotJobStatus.IN_PROGRESS);
        e.setJobStartedAt(LocalDateTime.now());
        if (e.getPilotArrivedAt() == null) e.setPilotArrivedAt(LocalDateTime.now());
        e.setStatus(EnrollmentStatus.ENROLLED);
        log.info("Pilot {} started job {}", pilotId, e.getServiceEnrollmentId());
        ServiceEnrollment started = jobRepository.save(e);
        notificationService.customerJobStarted(started);
        return toDetail(started, p);
    }

    @Transactional
    public JobDetail complete(Long pilotId, Long jobId, java.time.Instant tappedAt, boolean needsProof) {
        pilotRepository.findByIdForUpdate(pilotId); // one at a time, so a bonus is counted right
        Pilot p = loadPilot(pilotId);
        ServiceEnrollment e = loadMyJob(pilotId, jobId);
        // The phone lost the first answer and sent it again
        if (e.getPilotJobStatus() == PilotJobStatus.COMPLETED) return toDetail(e, p);
        if (e.getPilotJobStatus() != PilotJobStatus.IN_PROGRESS) throw new ResponseStatusException(HttpStatus.CONFLICT, "Start the job with the customer OTP first");
        if (needsProof && !photoService.has(pilotId, jobId, JobPhotoStage.AFTER)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Add a photo of the finished work before you complete the job");
        }
        e.setPilotJobStatus(PilotJobStatus.COMPLETED);
        LocalDateTime completedAt = completionTime(tappedAt, e.getJobStartedAt());
        e.setJobCompletedAt(completedAt);
        e.setStatus(EnrollmentStatus.COMPLETED);
        jobRepository.save(e);
        p.setCompletedJobs((p.getCompletedJobs() == null ? 0 : p.getCompletedJobs()) + 1);
        pilotRepository.save(p);
        bonusService.afterCompletion(pilotId, completedAt);
        notificationService.customerJobCompleted(e);
        return toDetail(e, p);
    }

    /** The phone's time is used only when it is possible: after the start and not in the future. */
    private static LocalDateTime completionTime(java.time.Instant tappedAt, LocalDateTime startedAt) {
        LocalDateTime now = LocalDateTime.now();
        if (tappedAt == null) return now;
        LocalDateTime tapped = LocalDateTime.ofInstant(tappedAt, java.time.ZoneId.systemDefault());
        return tapped.isAfter(now) || startedAt == null || tapped.isBefore(startedAt) ? now : tapped;
    }

    @Transactional
    public void updateJobLocation(Long pilotId, Long jobId, Double lat, Double lng) {
        if (lat == null || lng == null || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new IllegalArgumentException("Invalid location");
        }
        ServiceEnrollment e = loadMyJob(pilotId, jobId);
        if (!isActive(e.getPilotJobStatus())) return; // job mudinjiduchu na ignore
        LocalDateTime now = LocalDateTime.now();
        e.setPilotLat(lat);
        e.setPilotLng(lng);
        e.setPilotLocationUpdatedAt(now);
        jobRepository.save(e);

        Pilot p = loadPilot(pilotId);
        p.setLat(lat);
        p.setLng(lng);
        p.setLocationUpdatedAt(now);
        pilotRepository.save(p);
    }

    private List<JobCard> availableJobs(Pilot p) {
        Set<Long> serviceIds = new HashSet<>();
        for (ServiceEntity s : p.getSpecialities()) serviceIds.add(s.getId());
        if (serviceIds.isEmpty()) return List.of();
        Set<Long> declined = declineRepository.findEnrollmentIdsByPilotId(p.getId());
        List<ServiceEnrollment> mine = activeJobs(p.getId());
        Set<LocalDate> daysOff = dayOffRepository.findDays(p.getId());
        return jobRepository.findOpenJobs(serviceIds, CLOSED).stream()
                .filter(e -> !declined.contains(e.getId()))
                .filter(e -> mine.stream().noneMatch(m -> clash(m, e)))
                .filter(e -> !daysOff.contains(parseDate(e.getBookingDate())) && PilotAvailabilityService.inHours(p, e))
                .filter(e -> withinReach(e, p))
                .filter(e -> { LocalDate d = parseDate(e.getBookingDate()); return d == null || !d.isBefore(LocalDate.now()); })
                .map(e -> toCard(e, p))
                .sorted(Comparator.comparing(c -> c.distanceKm() == null ? Double.MAX_VALUE : c.distanceKm()))
                .limit(20)
                .toList();
    }

    private boolean isOpenFor(ServiceEnrollment e, Pilot p) {
        return e.getAssignedPilotId() == null
                && "PAID".equals(e.getPaymentStatus())
                && !CLOSED.contains(e.getStatus())
                && p.getSpecialities().stream().anyMatch(s -> Objects.equals(s.getId(), e.getServiceId()))
                && !declineRepository.existsByPilotIdAndEnrollmentId(p.getId(), e.getId())
                && withinReach(e, p);
    }

    private boolean withinReach(ServiceEnrollment e, Pilot p) {
        Double d = distance(e, p);
        if (d == null) return true;
        int reach = p.getServiceRadiusKm() == null ? 25 : p.getServiceRadiusKm();
        return d <= reach;
    }

    private static Double distance(ServiceEnrollment e, Pilot p) {
        if (e.getSiteLat() == null || e.getSiteLng() == null || p.getLat() == null || p.getLng() == null) return null;
        return Math.round(PilotService.distanceKm(p.getLat(), p.getLng(), e.getSiteLat(), e.getSiteLng()) * 10) / 10.0;
    }

    BigDecimal payoutFor(ServiceEnrollment e) {
        if (e.getAmount() == null) return BigDecimal.ZERO;
        return e.getAmount().divide(GST_FACTOR, 2, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(payoutPercent)).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_DOWN);
    }

    private JobCard toCard(ServiceEnrollment e, Pilot p) {
        BigDecimal payout = e.getPilotPayout() != null ? e.getPilotPayout() : payoutFor(e);
        return new JobCard(e.getId(), e.getServiceEnrollmentId(), e.getServiceName(), e.getPackageName(),
                isoDate(e.getBookingDate()), e.getSlotTime(), areaPreview(e.getAddress()), distance(e, p), payout, e.getPilotJobStatus());
    }

    private JobDetail toDetail(ServiceEnrollment e, Pilot p) {
        return new JobDetail(e.getId(), e.getServiceEnrollmentId(), e.getServiceName(), e.getPackageName(),
                isoDate(e.getBookingDate()), e.getSlotTime(), e.getFullName(), e.getMobileNumber(), e.getAddress(),
                "N/A".equals(e.getAdditionalNotes()) ? null : e.getAdditionalNotes(),
                e.getSiteLat(), e.getSiteLng(), distance(e, p), e.getPilotPayout(), e.getPilotJobStatus(),
                e.getPilotAssignedAt(), e.getPilotArrivedAt(), e.getJobStartedAt(), e.getJobCompletedAt(),
                photoService.list(p.getId(), e.getId()));
    }

    private static String distanceText(int metres) {
        return metres < 1000 ? metres + " m" : String.format(Locale.ENGLISH, "%.1f km", metres / 1000.0);
    }

    static String areaPreview(String address) {
        if (address == null || address.isBlank()) return null;
        String[] parts = Arrays.stream(address.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .filter(s -> !s.matches(".*\\d{6}.*")).toArray(String[]::new);
        if (parts.length == 0) return null;
        if (parts.length <= 2) return parts[parts.length - 1];
        return parts[parts.length - 2] + ", " + parts[parts.length - 1];
    }

    /** The pilot app sorts and labels jobs by yyyy-MM-dd; a date we cannot read is sent as it is. */
    private static String isoDate(String raw) {
        LocalDate d = parseDate(raw);
        return d == null ? raw : d.toString();
    }

    public static LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        if (s.length() > 10 && s.charAt(4) == '-') s = s.substring(0, 10);
        for (DateTimeFormatter f : DATE_FORMATS) {
            try { return LocalDate.parse(s, f); } catch (Exception ignored) { }
        }
        return null;
    }

    private static boolean isActive(PilotJobStatus s) {
        return s != null && ACTIVE.contains(s);
    }

    private static BigDecimal sumPayout(List<ServiceEnrollment> list) {
        return list.stream().map(e -> e.getPilotPayout() == null ? BigDecimal.ZERO : e.getPilotPayout())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private ServiceEnrollment loadMyJob(Long pilotId, Long jobId) {
        ServiceEnrollment e = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        if (!Objects.equals(e.getAssignedPilotId(), pilotId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found");
        return e;
    }

    private Pilot loadPilot(Long pilotId) {
        return pilotRepository.findWithSpecialitiesById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Partner account not found"));
    }

    private static void requireApproved(Pilot p) {
        if (p.getStatus() != PilotStatus.APPROVED) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Jobs unlock after your profile is approved");
    }
}
