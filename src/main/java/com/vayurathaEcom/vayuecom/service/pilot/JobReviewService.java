package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.ReviewForm;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.ReviewRequest;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.ReviewView;
import com.vayurathaEcom.vayuecom.enitity.pilot.JobReview;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.ReviewerRole;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.JobReviewRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobReviewService {

    private static final int MAX_TAGS = 8;
    private static final int MAX_COMMENT = 500;

    private final JobReviewRepository reviewRepository;
    private final PilotJobRepository jobRepository;
    private final PilotRepository pilotRepository;
    private final ServiceRepository serviceRepository;
    private final PilotAppService pilotAppService;

    @Transactional(readOnly = true)
    public ReviewForm customerForm(String customerEmail, Long bookingId) {
        ServiceEnrollment e = customerBooking(customerEmail, bookingId);
        Pilot pilot = e.getAssignedPilotId() == null ? null : pilotRepository.findById(e.getAssignedPilotId()).orElse(null);
        return form(e, ReviewerRole.CUSTOMER,
                e.getAssignedPilotName(),
                pilot == null ? null : pilotAppService.photoUrl(pilot.getProfileImage()));
    }

    @Transactional
    public ReviewForm customerSubmit(String customerEmail, Long bookingId, ReviewRequest req) {
        ServiceEnrollment e = customerBooking(customerEmail, bookingId);
        save(e, ReviewerRole.CUSTOMER, req);

        // Pilot oda average rating update
        pilotRepository.findById(e.getAssignedPilotId()).ifPresent(p -> {
            int count = p.getRatingCount() == null ? 0 : p.getRatingCount();
            double avg = p.getRating() == null ? 0 : p.getRating();
            double updated = (avg * count + req.rating()) / (count + 1);
            p.setRating(Math.round(updated * 10) / 10.0);
            p.setRatingCount(count + 1);
            pilotRepository.save(p);
        });
        return customerForm(customerEmail, bookingId);
    }

    @Transactional(readOnly = true)
    public ReviewForm pilotForm(Long pilotId, Long jobId) {
        ServiceEnrollment e = pilotJob(pilotId, jobId);
        return form(e, ReviewerRole.PILOT, e.getFullName(), null);
    }

    @Transactional
    public ReviewForm pilotSubmit(Long pilotId, Long jobId, ReviewRequest req) {
        ServiceEnrollment e = pilotJob(pilotId, jobId);
        save(e, ReviewerRole.PILOT, req);
        return pilotForm(pilotId, jobId);
    }

    private ReviewForm form(ServiceEnrollment e, ReviewerRole role, String otherName, String otherPhoto) {
        ReviewTagCatalog.Options opts = optionsFor(e, role);
        ReviewView mine = reviewRepository.findByEnrollmentIdAndReviewer(e.getId(), role)
                .map(JobReviewService::toView).orElse(null);
        boolean done = e.getPilotJobStatus() == PilotJobStatus.COMPLETED && e.getAssignedPilotId() != null;
        return new ReviewForm(e.getId(), e.getServiceEnrollmentId(), e.getServiceName(),
                otherName, otherPhoto, done && mine == null, mine,
                opts.positive(), opts.improve());
    }

    private void save(ServiceEnrollment e, ReviewerRole role, ReviewRequest req) {
        if (e.getPilotJobStatus() != PilotJobStatus.COMPLETED || e.getAssignedPilotId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You can review once the job is completed");
        }
        if (req == null || req.rating() == null || req.rating() < 1 || req.rating() > 5) {
            throw new IllegalArgumentException("Select a star rating from 1 to 5");
        }
        if (reviewRepository.findByEnrollmentIdAndReviewer(e.getId(), role).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this job");
        }
        ReviewTagCatalog.Options opts = optionsFor(e, role);
        Set<String> allowed = new HashSet<>(req.rating() >= 4 ? opts.positive() : opts.improve());
        List<String> tags = req.tags() == null ? List.of() : req.tags().stream()
                                                             .filter(Objects::nonNull).map(String::trim).filter(allowed::contains)
                                                             .distinct().limit(MAX_TAGS).toList();

        String comment = req.comment() == null ? null : req.comment().trim();
        if (comment != null && comment.isEmpty()) comment = null;
        if (comment != null && comment.length() > MAX_COMMENT) comment = comment.substring(0, MAX_COMMENT);

        try {
            reviewRepository.save(JobReview.builder()
                    .enrollmentId(e.getId())
                    .pilotId(e.getAssignedPilotId())
                    .customerEmail(e.getEmail() == null ? "" : e.getEmail().toLowerCase())
                    .reviewer(role)
                    .rating(req.rating())
                    .tags(tags.isEmpty() ? null : String.join("|", tags))
                    .comment(comment)
                    .serviceName(e.getServiceName())
                    .build());
        } catch (DataIntegrityViolationException dup) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this job");
        }
        log.info("{} review for job {}: {} stars", role, e.getServiceEnrollmentId(), req.rating());
    }

    private ReviewTagCatalog.Options optionsFor(ServiceEnrollment e, ReviewerRole role) {
        String category = e.getServiceId() == null ? null
                : serviceRepository.findById(e.getServiceId()).map(s -> s.getCategory()).orElse(null);
        return ReviewTagCatalog.options(e.getServiceName(), category, role);
    }

    private ServiceEnrollment customerBooking(String email, Long bookingId) {
        return jobRepository.findById(bookingId)
                .filter(x -> x.getEmail() != null && x.getEmail().equalsIgnoreCase(email))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
    }

    private ServiceEnrollment pilotJob(Long pilotId, Long jobId) {
        return jobRepository.findById(jobId)
                .filter(x -> Objects.equals(x.getAssignedPilotId(), pilotId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
    }

    private static ReviewView toView(JobReview r) {
        List<String> tags = r.getTags() == null || r.getTags().isBlank() ? List.of() : List.of(r.getTags().split("\\|"));
        return new ReviewView(r.getRating(), tags, r.getComment(), r.getCreatedAt());
    }
}
