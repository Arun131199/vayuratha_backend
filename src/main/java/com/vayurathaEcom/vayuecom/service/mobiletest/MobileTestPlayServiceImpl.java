package com.vayurathaEcom.vayuecom.service.mobiletest;

import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.*;
import com.vayurathaEcom.vayuecom.enitity.MobileTest;
import com.vayurathaEcom.vayuecom.enitity.MobileTest.ExamStatus;
import com.vayurathaEcom.vayuecom.enitity.MobileTestAttempt;
import com.vayurathaEcom.vayuecom.enitity.MobileTestAttempt.AttemptStatus;
import com.vayurathaEcom.vayuecom.enitity.MobileTestPayment;
import com.vayurathaEcom.vayuecom.enitity.MobileTestPayment.PaymentStatus;
import com.vayurathaEcom.vayuecom.enitity.MobileTestQuestion;
import com.vayurathaEcom.vayuecom.enitity.ScoreCoupon;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestAttemptRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestPaymentRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestQuestionRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MobileTestPlayServiceImpl {

    private static final Set<String> OPTIONS = Set.of("A", "B", "C", "D");

    private final MobileTestRepository tests;
    private final MobileTestQuestionRepository questions;
    private final MobileTestPaymentRepository payments;
    private final MobileTestAttemptRepository attempts;
    private final ScoreCouponServiceImpl couponService;
    private final PaymentGatewayBridge gateway;

    @Value("${mobiletest.default-price:100}")
    private BigDecimal defaultPrice;

    @Value("${mobiletest.submit-grace-seconds:30}")
    private long graceSeconds;


    @Transactional(readOnly = true)
    public TestSummary getDefaultTest() {
        List<MobileTest> available = tests.findAvailable(ExamStatus.LIVE, Instant.now(), PageRequest.of(0, 1));
        if (available.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Test is not in Live");
        }
        MobileTest t = available.get(0);
        return new TestSummary(t.getId(), t.getTitle(), t.getCategory(), t.getQuestionCount(),
                t.getDurationMinutes(), effectivePrice(t), t.getStartTime(), t.getEndTime());
    }


    @Transactional
    public PaymentInitResponse initiatePayment(Long userId, Long testId) {
        MobileTest test = requireAvailable(testId);

        // already paid but exam innum ezhutha - thirumba pay panna vendaam
        boolean hasUnusedPaid = payments
                .findByUserIdAndTestIdAndStatusOrderByIdDesc(userId, testId, PaymentStatus.SUCCESS).stream()
                .anyMatch(p -> attempts.findByPaymentId(p.getId())
                        .map(a -> a.getStatus() == AttemptStatus.IN_PROGRESS && !isPastDeadline(a, test))
                        .orElse(true));
        if (hasUnusedPaid) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already paid - you can start the exam");
        }

        MobileTestPayment payment = new MobileTestPayment();
        payment.setUserId(userId);
        payment.setTest(test);
        payment.setAmount(effectivePrice(test));
        payment.setStatus(PaymentStatus.PENDING);
        payment = payments.save(payment);

        PaymentGatewayBridge.GatewayOrder order = gateway.createOrder(payment);
        payment.setGatewayOrderId(order.orderId());
        return new PaymentInitResponse(payment.getId(), order.orderId(), payment.getAmount(), "INR", order.clientData());
    }

    @Transactional
    public PaymentStatusResponse confirmPayment(Long userId, Long paymentId, ConfirmPaymentRequest req) {
        MobileTestPayment payment = payments.findByIdAndUserId(paymentId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return new PaymentStatusResponse(payment.getId(), payment.getStatus().name());
        }
        if (!req.orderId().equals(payment.getGatewayOrderId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order id miss match");
        }
        boolean ok = gateway.verify(payment, req.orderId(), req.gatewayPaymentId(), req.signature());
        if (!ok) {
            payment.setStatus(PaymentStatus.FAILED);
            payments.save(payment);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment is not verifed ");
        }
        markSuccess(payment, req.gatewayPaymentId());
        return new PaymentStatusResponse(payment.getId(), payment.getStatus().name());
    }

    @Transactional
    public void onGatewaySuccess(String orderId, String gatewayPaymentId) {
        payments.findByGatewayOrderId(orderId).ifPresent(p -> {
            if (p.getStatus() != PaymentStatus.SUCCESS) {
                markSuccess(p, gatewayPaymentId);
            }
        });
    }

    private void markSuccess(MobileTestPayment payment, String gatewayPaymentId) {
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setGatewayPaymentId(gatewayPaymentId);
        payment.setPaidAt(Instant.now());
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public StartAttemptResponse startAttempt(Long userId, Long testId) {
        MobileTest test = requireAvailable(testId);
        List<MobileTestPayment> paid = payments
                .findByUserIdAndTestIdAndStatusOrderByIdDesc(userId, testId, PaymentStatus.SUCCESS);
        for (MobileTestPayment p : paid) {
            Optional<MobileTestAttempt> existing = attempts.findByPaymentId(p.getId());
            if (existing.isPresent() && existing.get().getStatus() == AttemptStatus.IN_PROGRESS) {
                MobileTestAttempt a = existing.get();
                if (!isPastDeadline(a, test)) {
                    return buildStartResponse(a, test);
                }
                expire(a);
            }
        }

        MobileTestPayment unused = paid.stream()
                .filter(p -> !attempts.existsByPaymentId(p.getId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "You need to pay for start the exam"));

        List<MobileTestQuestion> pool = new ArrayList<>(questions.findAllByTestId(testId));
        if (pool.size() < test.getQuestionCount()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Exam questions aren't ready now");
        }
        Collections.shuffle(pool);
        List<MobileTestQuestion> served = pool.subList(0, test.getQuestionCount());

        MobileTestAttempt attempt = new MobileTestAttempt();
        attempt.setUserId(userId);
        attempt.setTest(test);
        attempt.setPayment(unused);
        attempt.setStatus(AttemptStatus.IN_PROGRESS);
        attempt.setStartedAt(Instant.now());
        attempt.setTotalQuestions(served.size());
        attempt.setQuestionIds(served.stream().map(q -> String.valueOf(q.getId())).collect(Collectors.joining(",")));

        try {
            attempt = attempts.saveAndFlush(attempt);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Exam already started");
        }
        return buildStartResponse(attempt, test);
    }

    @Transactional
    public ResultResponse submit(Long userId, Long attemptId, SubmitRequest req) {
        MobileTestAttempt attempt = attempts.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "You don't have an attempts"));
        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            return toResult(attempt);
        }

        MobileTest test = attempt.getTest();
        if (isPastDeadline(attempt, test)) {
            expire(attempt);
            return toResult(attempt);
        }

        Set<Long> servedIds = parseIds(attempt.getQuestionIds());
        Map<Long, MobileTestQuestion> byId = questions.findAllById(servedIds).stream()
                .collect(Collectors.toMap(MobileTestQuestion::getId, Function.identity()));

        for (AnswerItem item : req.answers()) {
            if (item == null || item.questionId() == null || !servedIds.contains(item.questionId())) {
                continue;
            }
            String selected = item.selected() == null ? "" : item.selected().trim().toUpperCase();
            if (!OPTIONS.contains(selected)) {
                continue;
            }
            attempt.getAnswers().put(item.questionId(), selected);
        }

        int score = 0;
        for (Map.Entry<Long, String> e : attempt.getAnswers().entrySet()) {
            MobileTestQuestion q = byId.get(e.getKey());
            if (q != null && q.getCorrectAnswer().equals(e.getValue())) {
                score++;
            }
        }

        int total = servedIds.size();
        double percentage = total == 0 ? 0 : Math.round(score * 10000.0 / total) / 100.0;

        attempt.setScore(score);
        attempt.setTotalQuestions(total);
        attempt.setPercentage(percentage);
        attempt.setStatus(AttemptStatus.SUBMITTED);
        attempt.setSubmittedAt(Instant.now());

        couponService.issueIfEligible(userId, attempt.getId(), percentage)
                .ifPresent(c -> attempt.setCouponCode(c.getCode()));

        return toResult(attempt);
    }

    @Transactional(readOnly = true)
    public ResultResponse getResult(Long userId, Long attemptId) {
        MobileTestAttempt attempt = attempts.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "You don't have an attempts"));
        return toResult(attempt);
    }

    // ---------- helpers ----------

    private MobileTest requireAvailable(Long testId) {
        MobileTest t = tests.findById(testId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No exam found"));
        Instant now = Instant.now();
        boolean live = t.getStatus() == ExamStatus.LIVE
                && !Boolean.TRUE.equals(t.getIsArchived())
                && !Boolean.TRUE.equals(t.getJobTest()) // job tests are taken from the job application only
                && (t.getStartTime() == null || !now.isBefore(t.getStartTime()))
                && (t.getEndTime() == null || !now.isAfter(t.getEndTime()));
        if (!live) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No exams are in live");
        }
        return t;
    }

    private boolean isPastDeadline(MobileTestAttempt a, MobileTest test) {
        Instant deadline = a.getStartedAt()
                .plus(test.getDurationMinutes(), ChronoUnit.MINUTES)
                .plusSeconds(graceSeconds);
        return Instant.now().isAfter(deadline);
    }

    private void expire(MobileTestAttempt a) {
        a.setStatus(AttemptStatus.EXPIRED);
        a.setScore(0);
        a.setPercentage(0.0);
        a.setSubmittedAt(Instant.now());
    }

    private StartAttemptResponse buildStartResponse(MobileTestAttempt a, MobileTest test) {
        List<Long> orderedIds = new ArrayList<>(parseIds(a.getQuestionIds()));
        Map<Long, MobileTestQuestion> byId = questions.findAllById(orderedIds).stream()
                .collect(Collectors.toMap(MobileTestQuestion::getId, Function.identity()));
        List<QuestionPublic> list = orderedIds.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .map(q -> new QuestionPublic(q.getId(), q.getQuestion(), q.getOptionA(), q.getOptionB(), q.getOptionC(), q.getOptionD()))
                .toList();
        Instant expiresAt = a.getStartedAt().plus(test.getDurationMinutes(), ChronoUnit.MINUTES);
        return new StartAttemptResponse(a.getId(), a.getStartedAt(), expiresAt, test.getDurationMinutes(), list);
    }

    private ResultResponse toResult(MobileTestAttempt a) {
        Integer discount = null;
        Instant couponExpiry = null;
        if (a.getCouponCode() != null) {
            Optional<ScoreCoupon> c = couponService.findByCode(a.getCouponCode());
            if (c.isPresent()) {
                discount = c.get().getDiscountPercent();
                couponExpiry = c.get().getExpiresAt();
            }
        }
        return new ResultResponse(a.getId(), a.getStatus().name(), a.getScore(), a.getTotalQuestions(),
                a.getPercentage(), a.getCouponCode(), discount, couponExpiry);
    }

    // LinkedHashSet - served order maintain aagum
    private Set<Long> parseIds(String csv) {
        if (csv == null || csv.isBlank()) {
            return new LinkedHashSet<>();
        }
        return Arrays.stream(csv.split(",")).map(String::trim).map(Long::valueOf)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private BigDecimal effectivePrice(MobileTest t) {
        return t.getPrice() != null ? t.getPrice() : defaultPrice;
    }
}