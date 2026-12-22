package com.vayurathaEcom.vayuecom.service.jobs;

import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.JobTestSubmitted;
import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.AnswerItem;
import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.QuestionPublic;
import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.StartAttemptResponse;
import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.SubmitRequest;
import com.vayurathaEcom.vayuecom.enitity.MobileTest;
import com.vayurathaEcom.vayuecom.enitity.MobileTestQuestion;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobApplication;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobPosting;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobTestAttempt;
import com.vayurathaEcom.vayuecom.enums.jobs.StageResult;
import com.vayurathaEcom.vayuecom.repository.jobs.JobApplicationRepository;
import com.vayurathaEcom.vayuecom.repository.jobs.JobPostingRepository;
import com.vayurathaEcom.vayuecom.repository.jobs.JobTestAttemptRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestQuestionRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Step 2 of a job application: the candidate takes the test linked to the job, once, in the app.
 * It is free and gives no coupon; staff read the score in the dashboard and pass or fail the step.
 */
@Service
@RequiredArgsConstructor
public class JobTestService {

    private static final Set<String> OPTIONS = Set.of("A", "B", "C", "D");
    /** Answers sent a little after the timer (slow network) still count. */
    private static final long GRACE_SECONDS = 60;

    private final JobApplicationRepository applications;
    private final JobPostingRepository jobs;
    private final JobTestAttemptRepository attempts;
    private final MobileTestRepository tests;
    private final MobileTestQuestionRepository questions;

    @Transactional
    public StartAttemptResponse start(Long userId, Long applicationId) {
        JobApplication app = ownApplication(userId, applicationId);
        JobPosting job = jobs.findById(app.getJobId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));

        if (app.getOnlineInterviewResult() != StageResult.PASSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The test opens after you clear the online interview");
        }
        if (app.getTestResult() != null && app.getTestResult() != StageResult.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The result of your test is already out");
        }
        if (job.getJobTestId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The test for this job is not ready yet. We will let you know");
        }

        Optional<JobTestAttempt> existing = attempts.findByApplicationId(applicationId);
        if (existing.isPresent()) {
            JobTestAttempt a = existing.get();
            if (a.getStatus() == JobTestAttempt.Status.SUBMITTED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already submitted this test");
            }
            if (Instant.now().isAfter(expiresAt(a).plusSeconds(GRACE_SECONDS))) {
                score(a, List.of());
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Time is up. Your test has been submitted");
            }
            return toStartResponse(a); // continue where they left off
        }

        MobileTest test = tests.findById(job.getJobTestId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The test for this job is not ready yet"));
        List<MobileTestQuestion> pool = new ArrayList<>(questions.findAllByTestId(test.getId()));
        if (pool.isEmpty() || pool.size() < test.getQuestionCount()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The test questions are not ready yet. Please try again later");
        }
        Collections.shuffle(pool);
        List<MobileTestQuestion> served = pool.subList(0, test.getQuestionCount());

        JobTestAttempt attempt = JobTestAttempt.builder()
                .applicationId(applicationId)
                .userId(userId)
                .testId(test.getId())
                .questionIds(served.stream().map(q -> String.valueOf(q.getId())).collect(Collectors.joining(",")))
                .status(JobTestAttempt.Status.IN_PROGRESS)
                .durationMinutes(test.getDurationMinutes())
                .startedAt(Instant.now())
                .totalQuestions(served.size())
                .build();
        try {
            attempt = attempts.saveAndFlush(attempt);
        } catch (DataIntegrityViolationException e) {
            // started twice at the same moment: use the one that was saved
            attempt = attempts.findByApplicationId(applicationId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Test already started"));
        }
        return toStartResponse(attempt);
    }

    @Transactional
    public JobTestSubmitted submit(Long userId, Long applicationId, SubmitRequest req) {
        ownApplication(userId, applicationId);
        JobTestAttempt attempt = attempts.findByApplicationId(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Start the test first"));
        if (attempt.getStatus() == JobTestAttempt.Status.SUBMITTED) {
            return new JobTestSubmitted(applicationId, "Your test is already submitted. Our team will share the result soon");
        }
        // after the timer (plus a little grace) the answers no longer count
        boolean late = Instant.now().isAfter(expiresAt(attempt).plusSeconds(GRACE_SECONDS));
        score(attempt, late || req == null ? List.of() : req.answers());
        return new JobTestSubmitted(applicationId, "Test submitted. Our team will review it and share the result soon");
    }

    private void score(JobTestAttempt attempt, List<AnswerItem> answers) {
        Set<Long> served = parseIds(attempt.getQuestionIds());
        Map<Long, MobileTestQuestion> byId = questions.findAllById(served).stream()
                .collect(Collectors.toMap(MobileTestQuestion::getId, Function.identity()));
        Map<Long, String> given = new LinkedHashMap<>();
        for (AnswerItem item : answers == null ? List.<AnswerItem>of() : answers) {
            if (item == null || item.questionId() == null || !served.contains(item.questionId())) continue;
            String selected = item.selected() == null ? "" : item.selected().trim().toUpperCase(Locale.ROOT);
            if (OPTIONS.contains(selected)) given.put(item.questionId(), selected);
        }
        int score = 0;
        for (Map.Entry<Long, String> e : given.entrySet()) {
            MobileTestQuestion q = byId.get(e.getKey());
            if (q != null && q.getCorrectAnswer() != null && q.getCorrectAnswer().trim().equalsIgnoreCase(e.getValue())) {
                score++;
            }
        }
        int total = served.size();
        attempt.setAnswers(given.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(",")));
        attempt.setScore(score);
        attempt.setTotalQuestions(total);
        attempt.setPercentage(total == 0 ? 0 : Math.round(score * 10000.0 / total) / 100.0);
        attempt.setStatus(JobTestAttempt.Status.SUBMITTED);
        attempt.setSubmittedAt(Instant.now());
        attempts.save(attempt);
    }

    private JobApplication ownApplication(Long userId, Long applicationId) {
        JobApplication app = applications.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
        if (!Objects.equals(app.getUserId(), userId)) {
            // "not found" on purpose: do not reveal someone else's application
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
        }
        return app;
    }

    private StartAttemptResponse toStartResponse(JobTestAttempt a) {
        List<Long> ids = new ArrayList<>(parseIds(a.getQuestionIds()));
        Map<Long, MobileTestQuestion> byId = questions.findAllById(ids).stream()
                .collect(Collectors.toMap(MobileTestQuestion::getId, Function.identity()));
        List<QuestionPublic> list = ids.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .map(q -> new QuestionPublic(q.getId(), q.getQuestion(), q.getOptionA(), q.getOptionB(), q.getOptionC(), q.getOptionD()))
                .toList();
        return new StartAttemptResponse(a.getId(), a.getStartedAt(), expiresAt(a), a.getDurationMinutes(), list);
    }

    private static Instant expiresAt(JobTestAttempt a) {
        return a.getStartedAt().plus(a.getDurationMinutes(), ChronoUnit.MINUTES);
    }

    private static Set<Long> parseIds(String csv) {
        if (csv == null || csv.isBlank()) return new LinkedHashSet<>();
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).map(Long::valueOf)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
