package com.vayurathaEcom.vayuecom.service.jobs;

import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.PublicJobResponse;
import com.vayurathaEcom.vayuecom.serviceImpl.NotificationBroadcastService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Tells every app user about a newly posted job. */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobAlertService {

    private final JobService jobService;
    private final NotificationBroadcastService broadcastService;

    /**
     * Call after the job is saved. Only jobs users can really see and apply for are announced (not one
     * in a hidden category or past its deadline). A push problem never fails the posting.
     *
     * @return how many users it goes to
     */
    public int newJobPosted(Long jobId, String postedBy) {
        try {
            PublicJobResponse job = jobService.listPublicJobs().stream()
                    .filter(j -> Objects.equals(j.id(), jobId))
                    .findFirst()
                    .orElse(null);
            if (job == null) return 0;

            String details = Stream.of(job.location(), job.workMode(), job.salaryRange())
                    .filter(v -> v != null && !v.isBlank())
                    .collect(Collectors.joining(" • "));
            return broadcastService.broadcastOffer("New job: " + job.title(), details + ". Tap to apply.",
                    null, "Jobs", Map.of("type", "JOB_POSTED", "jobId", jobId), postedBy);
        } catch (Exception e) {
            log.warn("New job {} was posted but its notification failed: {}", jobId, e.getMessage());
            return 0;
        }
    }
}
