package com.vayurathaEcom.vayuecom.service.mobiletest;

import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.PageResponse;
import com.vayurathaEcom.vayuecom.enitity.MobileTest;
import com.vayurathaEcom.vayuecom.enitity.MobileTest.ExamStatus;
import com.vayurathaEcom.vayuecom.enitity.MobileTestAttempt;
import com.vayurathaEcom.vayuecom.enitity.MobileTestPayment;
import com.vayurathaEcom.vayuecom.enitity.MobileTestPayment.PaymentStatus;
import com.vayurathaEcom.vayuecom.enitity.MobileTestQuestion;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestAttemptRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestPaymentRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestQuestionRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class    AdminMobileTestServiceImpl {

    private static final Set<String> OPTIONS = Set.of("A", "B", "C", "D");
    private static final int MAX_IMPORT_ROWS = 1000;

    private final MobileTestRepository tests;
    private final MobileTestQuestionRepository questions;
    private final MobileTestPaymentRepository payments;
    private final MobileTestAttemptRepository attempts;
    private final UserLookup userLookup;

    @Value("${mobiletest.default-price:100}")
    private BigDecimal defaultPrice;

    // ---------- exams ----------

    @Transactional
    public ExamResponse create(ExamRequest r) {
        validateWindow(r);
        MobileTest t = MobileTest.builder()
                .title(r.title().trim())
                .category(r.category().trim())
                .questionCount(r.questionCount())
                .durationMinutes(r.durationMinutes())
                .price(r.price() != null ? r.price() : defaultPrice)
                .startTime(r.startTime())
                .endTime(r.endTime())
                .status(ExamStatus.DRAFT)
                .isDefaultForNewUsers(!Boolean.TRUE.equals(r.jobTest())
                        && (r.isDefaultForNewUsers() == null || r.isDefaultForNewUsers()))
                .isArchived(false)
                .jobTest(Boolean.TRUE.equals(r.jobTest()))
                .build();
        return toResponse(tests.save(t));
    }

    @Transactional(readOnly = true)
    public PageResponse<ExamResponse> list(Pageable pageable) {
        return toPageResponse(tests.findActive(pageable).map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public ExamResponse get(Long id) {
        return toResponse(findTest(id));
    }

    @Transactional
    public ExamResponse update(Long id, ExamRequest r) {
        validateWindow(r);
        MobileTest t = findTest(id);
        boolean hasAttempts = attempts.existsByTestId(id);
        boolean structureChanged = !t.getQuestionCount().equals(r.questionCount())
                || !t.getDurationMinutes().equals(r.durationMinutes());
        if (hasAttempts && structureChanged) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User already wrote the exam - cannot change question count / duration ");
        }
        t.setTitle(r.title().trim());
        t.setCategory(r.category().trim());
        t.setQuestionCount(r.questionCount());
        t.setDurationMinutes(r.durationMinutes());
        t.setPrice(r.price() != null ? r.price() : defaultPrice);
        t.setStartTime(r.startTime());
        t.setEndTime(r.endTime());
        if (r.isDefaultForNewUsers() != null) {
            t.setIsDefaultForNewUsers(r.isDefaultForNewUsers());
        }
        if (r.jobTest() != null) {
            t.setJobTest(r.jobTest());
        }
        // a job test is never offered to app users as the paid test
        if (Boolean.TRUE.equals(t.getJobTest())) {
            t.setIsDefaultForNewUsers(false);
        }
        return toResponse(t);
    }

    @Transactional
    public ExamResponse changeStatus(Long id, String statusRaw) {
        MobileTest t = findTest(id);
        ExamStatus status;
        try {
            status = ExamStatus.valueOf(statusRaw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw bad("Status need to be on these options DRAFT / LIVE / CLOSED");
        }
        if (status == ExamStatus.LIVE) {
            long uploaded = questions.countByTestId(id);
            if (uploaded < t.getQuestionCount()) {
                throw bad("This test needs " + t.getQuestionCount() + " questions before it goes live. Uploaded so far: " + uploaded);
            }
            // a job test is free for applicants; only the test sold in the app needs a price
            if (!Boolean.TRUE.equals(t.getJobTest()) && effectivePrice(t).signum() <= 0) {
                throw bad("Set a price above 0 before this test goes live");
            }
        }
        t.setStatus(status);
        return toResponse(t);
    }

    @Transactional
    public void archive(Long id) {
        MobileTest t = findTest(id);
        t.setIsArchived(true);
        t.setStatus(ExamStatus.CLOSED);
    }

    @Transactional(readOnly = true)
    public PageResponse<ExamResponse> listArchived(Pageable pageable) {
        return toPageResponse(tests.findArchived(pageable).map(this::toResponse));
    }

    @Transactional
    public ExamResponse restore(Long id) {
        // findTest() skips archived exams, so look the exam up directly here
        MobileTest t = tests.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No Exam found"));
        t.setIsArchived(false); // stays CLOSED until an admin reopens it
        return toResponse(t);
    }

    // ---------- questions ----------

    @Transactional
    public ImportResult importQuestions(Long testId, QuestionImportRequest req) {
        MobileTest test = findTest(testId);
        if (req.questions() == null || req.questions().isEmpty()) {
            throw bad("Questions not found");
        }
        if (req.questions().size() > MAX_IMPORT_ROWS) {
            throw bad("Max" + MAX_IMPORT_ROWS + " questions");
        }

        boolean replace = Boolean.TRUE.equals(req.replaceExisting());
        if (replace && attempts.existsByPaymentId(testId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Users already wrote the exam - questions can't replace ");
        }

        Set<String> seen = new HashSet<>();
        if (replace) {
            questions.deleteAllByTestId(testId);
        } else {
            questions.findAllByTestId(testId).forEach(q -> seen.add(key(q.getQuestion())));
        }

        List<MobileTestQuestion> toSave = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<QuestionImportRow> rows = req.questions();

        for (int i = 0; i < rows.size(); i++) {
            QuestionImportRow row = rows.get(i);
            int excelRow = i + 2; // header row = 1
            String q = clean(row.question());
            String a = clean(row.optionA());
            String b = clean(row.optionB());
            String c = clean(row.optionC());
            String d = clean(row.optionD());
            String correct = clean(row.correct()).toUpperCase();

            if (q.isEmpty()) {
                errors.add("Row " + excelRow + ": question empty");
                continue;
            }
            if (a.isEmpty() || b.isEmpty() || c.isEmpty() || d.isEmpty()) {
                errors.add("Row " + excelRow + ": need 4 options");
                continue;
            }
            if (!OPTIONS.contains(correct)) {
                errors.add("Row " + excelRow + ": correct answer need to be within these options A/B/C/D ");
                continue;
            }
            if (q.length() > 3000 || a.length() > 500 || b.length() > 500 || c.length() > 500 || d.length() > 500) {
                errors.add("Row " + excelRow + ": text length is higher");
                continue;
            }
            if (!seen.add(key(q))) {
                errors.add("Row " + excelRow + ": duplicate question");
                continue;
            }
            toSave.add(MobileTestQuestion.builder()
                    .test(test)
                    .question(q)
                    .optionA(a)
                    .optionB(b)
                    .optionC(c)
                    .optionD(d)
                    .correctAnswer(correct)
                    .category(trimTo(row.category(), 100))
                    .difficulty(trimTo(row.difficulty(), 50))
                    .build());
        }
        questions.saveAll(toSave);
        return new ImportResult(toSave.size(), errors.size(), errors);
    }

    @Transactional(readOnly = true)
    public PageResponse<QuestionAdminResponse> listQuestions(Long testId, Pageable pageable) {
        findTest(testId);
        return toPageResponse(questions.findByTestId(testId, pageable).map(q -> new QuestionAdminResponse(
                q.getId(), q.getQuestion(), q.getOptionA(), q.getOptionB(), q.getOptionC(), q.getOptionD(),
                q.getCorrectAnswer(), q.getCategory(), q.getDifficulty())));
    }

    @Transactional
    public void deleteQuestion(Long testId, Long questionId) {
        MobileTest test = findTest(testId);
        MobileTestQuestion q = questions.findById(questionId)
                .filter(x -> x.getTest().getId().equals(testId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No Question found"));
        if (test.getStatus() == ExamStatus.LIVE && questions.countByTestId(testId) - 1 < test.getQuestionCount()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Exam is in LIVE - so question count can decrease, Change it to Draft");
        }
        questions.delete(q);
    }

    // ---------- participants (admin Users page) ----------

    @Transactional(readOnly = true)
    public PageResponse<ParticipantResponse> participants(Long testId, String statusRaw, Pageable pageable) {
        findTest(testId);
        Page<MobileTestPayment> page;
        if (statusRaw == null || statusRaw.isBlank()) {
            page = payments.findByTestId(testId, pageable);
        } else {
            PaymentStatus status;
            try {
                status = PaymentStatus.valueOf(statusRaw.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw bad("Payment status SUCCESS / PENDING / FAILED la onnu irukanum");
            }
            page = payments.findByTestIdAndStatus(testId, status, pageable);
        }

        List<Long> paymentIds = page.getContent().stream().map(MobileTestPayment::getId).toList();
        Map<Long, MobileTestAttempt> attemptByPayment = paymentIds.isEmpty()
                ? Map.of()
                : attempts.findByPaymentIds(paymentIds).stream()
                  .collect(Collectors.toMap(a -> a.getPayment().getId(), Function.identity()));

        Set<Long> userIds = page.getContent().stream().map(MobileTestPayment::getUserId).collect(Collectors.toSet());
        Map<Long, UserLookup.UserInfo> users = userLookup.findAll(userIds);

        return toPageResponse(page.map(p -> {
            MobileTestAttempt a = attemptByPayment.get(p.getId());
            UserLookup.UserInfo u = users.get(p.getUserId());

            Long timeTakenSeconds = null;
            if (a != null
                    && a.getStatus() == MobileTestAttempt.AttemptStatus.SUBMITTED
                    && a.getStartedAt() != null
                    && a.getSubmittedAt() != null) {
                timeTakenSeconds = Math.max(0L, Duration.between(a.getStartedAt(), a.getSubmittedAt()).getSeconds());
            }

            return new ParticipantResponse(
                    p.getId(),
                    p.getUserId(),
                    u != null ? u.name() : "User #" + p.getUserId(),
                    u != null ? u.email() : null,
                    u != null ? u.mobile() : null,
                    p.getGatewayPaymentId() != null ? p.getGatewayPaymentId() : "-",
                    u != null ? u.profile() : null,
                    p.getStatus().name(),
                    a != null ? a.getId() : null,
                    a != null ? a.getStatus().name() : "NOT_STARTED",
                    a != null ? a.getScore() : null,
                    a != null ? a.getTotalQuestions() : null,
                    a != null ? a.getPercentage() : null,
                    timeTakenSeconds,
                    a != null ? a.getStartedAt() : null,
                    a != null ? a.getSubmittedAt() : null,
                    a != null ? a.getCouponCode() : null,
                    p.getPaidAt());
        }));
    }

    // ---------- helpers ----------

    private MobileTest findTest(Long id) {
        return tests.findById(id)
                .filter(t -> !Boolean.TRUE.equals(t.getIsArchived()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No Exam found"));
    }

    private ExamResponse toResponse(MobileTest t) {
        return new ExamResponse(
                t.getId(), t.getTitle(), t.getCategory(), t.getQuestionCount(),
                questions.countByTestId(t.getId()), t.getDurationMinutes(), effectivePrice(t),
                t.getStartTime(), t.getEndTime(), t.getStatus().name(),
                t.getIsDefaultForNewUsers(), t.getCreatedAt(), Boolean.TRUE.equals(t.getJobTest()));
    }

    private BigDecimal effectivePrice(MobileTest t) {
        return t.getPrice() != null ? t.getPrice() : defaultPrice;
    }

    private void validateWindow(ExamRequest r) {
        if (r.startTime() != null && r.endTime() != null && !r.endTime().isAfter(r.startTime())) {
            throw bad("End time, need to after the start time");
        }
    }

    private static <T> PageResponse<T> toPageResponse(Page<T> page) {
        return PageResponse.<T>builder()
                .content(page.getContent())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }

    private static String trimTo(String s, int max) {
        String v = clean(s);
        if (v.isEmpty()) {
            return null;
        }
        return v.length() > max ? v.substring(0, max) : v;
    }

    private static String key(String question) {
        return question.trim().toLowerCase().replaceAll("\\s+", " ");
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
