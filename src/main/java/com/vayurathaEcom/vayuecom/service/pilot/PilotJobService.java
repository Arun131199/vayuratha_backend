package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotJobDecline;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobDeclineRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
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

@Slf4j
@Service
@RequiredArgsConstructor
public class PilotJobService {
    private static final List<EnrollmentStatus> CLOSED =
            List.of(EnrollmentStatus.REJECTED, EnrollmentStatus.DROPPED, EnrollmentStatus.COMPLETED, EnrollmentStatus.CANCELLED);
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
    private final PilotNotificationService notificationService;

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
                        && e.getJobCompletedAt().toLocalDate().equals(today)).toList());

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
                sumPayout(done.stream().filter(e -> !e.getJobCompletedAt().toLocalDate().isBefore(today)).toList()),
                sumPayout(done.stream().filter(e -> !e.getJobCompletedAt().toLocalDate().isBefore(weekStart)).toList()),
                sumPayout(done.stream().filter(e -> !e.getJobCompletedAt().toLocalDate().isBefore(monthStart)).toList()),
                sumPayout(done),
                done.size(),
                done.stream().limit(30).map(e -> toCard(e, p)).toList());
    }

    @Transactional(readOnly = true)
    public JobDetail detail(Long pilotId, Long jobId) {
        Pilot p = loadPilot(pilotId);
        return toDetail(loadMyJob(pilotId, jobId), p);
    }


    @Transactional
    public JobDetail accept(Long pilotId, Long jobId) {
        Pilot p = loadPilot(pilotId);
        requireApproved(p);
        if (!Boolean.TRUE.equals(p.getOnline())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Go online to accept jobs");

        ServiceEnrollment e = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        if (!isOpenFor(e, p)) throw new ResponseStatusException(HttpStatus.CONFLICT, "This job is no longer available");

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

    @Transactional
    public JobDetail arrived(Long pilotId, Long jobId) {
        jobRepository.findByIdForUpdate(jobId);
        Pilot p = loadPilot(pilotId);
        ServiceEnrollment e = loadMyJob(pilotId, jobId);
        if (e.getPilotJobStatus() != PilotJobStatus.ASSIGNED) throw new ResponseStatusException(HttpStatus.CONFLICT, "Job is not in assigned state");
        e.setPilotJobStatus(PilotJobStatus.ARRIVED);
        e.setPilotArrivedAt(LocalDateTime.now());
        ServiceEnrollment saved = jobRepository.save(e);
        notificationService.customerPilotArrived(saved);
        return toDetail(saved, p);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public JobDetail start(Long pilotId, Long jobId, String otp) {
        jobRepository.findByIdForUpdate(jobId);
        Pilot p = loadPilot(pilotId);
        ServiceEnrollment e = loadMyJob(pilotId, jobId);
        if (e.getPilotJobStatus() != PilotJobStatus.ASSIGNED && e.getPilotJobStatus() != PilotJobStatus.ARRIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Job already started or closed");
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
    public JobDetail complete(Long pilotId, Long jobId) {
        Pilot p = loadPilot(pilotId);
        ServiceEnrollment e = loadMyJob(pilotId, jobId);
        if (e.getPilotJobStatus() != PilotJobStatus.IN_PROGRESS) throw new ResponseStatusException(HttpStatus.CONFLICT, "Start the job with the customer OTP first");
        e.setPilotJobStatus(PilotJobStatus.COMPLETED);
        e.setJobCompletedAt(LocalDateTime.now());
        e.setStatus(EnrollmentStatus.COMPLETED);
        jobRepository.save(e);
        p.setCompletedJobs((p.getCompletedJobs() == null ? 0 : p.getCompletedJobs()) + 1);
        pilotRepository.save(p);
        notificationService.customerJobCompleted(e);
        return toDetail(e, p);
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
        return jobRepository.findOpenJobs(serviceIds, CLOSED).stream()
                .filter(e -> !declined.contains(e.getId()))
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

    private BigDecimal payoutFor(ServiceEnrollment e) {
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
                e.getPilotAssignedAt(), e.getPilotArrivedAt(), e.getJobStartedAt(), e.getJobCompletedAt());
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
        return s == PilotJobStatus.ASSIGNED || s == PilotJobStatus.ARRIVED || s == PilotJobStatus.IN_PROGRESS;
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
