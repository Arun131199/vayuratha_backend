package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.AdminCancelItem;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.AdminJobItem;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.AdminReviewItem;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.PilotOverview;
import com.vayurathaEcom.vayuecom.enitity.pilot.JobReview;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.ReviewerRole;
import com.vayurathaEcom.vayuecom.repository.pilot.JobReviewRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobCancellationRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PilotOverviewService {

    private static final int RECENT_LIMIT = 10;
    private static final int REVIEW_LIMIT = 50;

    private final PilotRepository pilotRepository;
    private final PilotJobRepository jobRepository;
    private final JobReviewRepository reviewRepository;
    private final PilotJobCancellationRepository cancellationRepository;
    private final com.vayurathaEcom.vayuecom.repository.pilot.PilotBonusRepository bonusRepository;

    @Transactional(readOnly = true)
    public PilotOverview overview(Long pilotId) {
        Pilot p = pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pilot not found"));
        List<ServiceEnrollment> jobs = jobRepository.findByAssignedPilotIdOrderByCreatedAtDesc(pilotId);

        Comparator<ServiceEnrollment> byDate = Comparator
                .comparing((ServiceEnrollment e) -> Optional.ofNullable(PilotJobService.parseDate(e.getBookingDate())).orElse(LocalDate.MAX))
                .thenComparing(e -> Optional.ofNullable(e.getPilotAssignedAt()).orElse(LocalDateTime.MAX));
        List<ServiceEnrollment> active = jobs.stream()
                .filter(e -> e.getPilotJobStatus() == PilotJobStatus.ASSIGNED
                        || e.getPilotJobStatus() == PilotJobStatus.ARRIVED
                        || e.getPilotJobStatus() == PilotJobStatus.IN_PROGRESS)
                .sorted(byDate)
                .toList();

        ServiceEnrollment current = active.stream().filter(e -> e.getPilotJobStatus() == PilotJobStatus.IN_PROGRESS).findFirst()
                .or(() -> active.stream().filter(e -> e.getPilotJobStatus() == PilotJobStatus.ARRIVED).findFirst())
                .or(() -> active.stream().filter(e -> e.getPilotLocationUpdatedAt() != null).findFirst())
                .orElse(null);

        List<AdminJobItem> upcoming = active.stream().filter(e -> e != current).map(PilotOverviewService::toJob).toList();

        List<ServiceEnrollment> completed = jobs.stream()
                .filter(e -> e.getPilotJobStatus() == PilotJobStatus.COMPLETED)
                .sorted(Comparator.comparing((ServiceEnrollment e) -> Optional.ofNullable(e.getJobCompletedAt()).orElse(LocalDateTime.MIN)).reversed())
                .toList();
        long cancelled = jobs.stream().filter(e -> e.getPilotJobStatus() == PilotJobStatus.CANCELLED).count();
        BigDecimal bonuses = bonusRepository.findByPilotIdOrderByEarnedAtDesc(pilotId).stream()
                .map(com.vayurathaEcom.vayuecom.enitity.pilot.PilotBonus::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal earnings = completed.stream().map(ServiceEnrollment::getPilotPayout)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<Long, ServiceEnrollment> jobById = jobs.stream().collect(Collectors.toMap(ServiceEnrollment::getId, Function.identity(), (a, b) -> a));
        List<AdminReviewItem> received = reviewRepository.findByPilotIdAndReviewerOrderByCreatedAtDesc(pilotId, ReviewerRole.CUSTOMER)
                .stream().limit(REVIEW_LIMIT).map(r -> toReview(r, jobById.get(r.getEnrollmentId()))).toList();
        List<AdminReviewItem> given = reviewRepository.findByPilotIdAndReviewerOrderByCreatedAtDesc(pilotId, ReviewerRole.PILOT)
                .stream().limit(REVIEW_LIMIT).map(r -> toReview(r, jobById.get(r.getEnrollmentId()))).toList();

        return new PilotOverview(
                PilotDroneService.toInfo(p),
                current == null ? null : toJob(current),
                upcoming,
                completed.stream().limit(RECENT_LIMIT).map(PilotOverviewService::toJob).toList(),
                completed.size(), cancelled, jobs.size(),
                earnings.add(bonuses),
                p.getRating(), p.getRatingCount(),
                received, given,
                cancellationRepository.findByPilotIdOrderByCreatedAtDesc(pilotId).stream()
                        .map(c -> new AdminCancelItem(c.getId(), c.getBookingCode(), c.getServiceName(),
                                c.getBookingDate(), c.getSlotTime(), c.getReason(), c.getCreatedAt())).toList());
    }

    private static AdminJobItem toJob(ServiceEnrollment e) {
        return new AdminJobItem(e.getId(), e.getServiceEnrollmentId(), e.getServiceName(), e.getPackageName(),
                e.getBookingDate(), e.getSlotTime(), e.getFullName(), e.getAddress(),
                e.getPilotJobStatus(), e.getPilotPayout(),
                e.getPilotAssignedAt(), e.getJobStartedAt(), e.getJobCompletedAt());
    }

    private static AdminReviewItem toReview(JobReview r, ServiceEnrollment e) {
        List<String> tags = r.getTags() == null || r.getTags().isBlank() ? List.of() : List.of(r.getTags().split("\\|"));
        return new AdminReviewItem(r.getEnrollmentId(),
                e == null ? null : e.getServiceEnrollmentId(),
                r.getServiceName(),
                e == null ? r.getCustomerEmail() : e.getFullName(),
                r.getRating(), tags, r.getComment(), r.getCreatedAt());
    }
}
