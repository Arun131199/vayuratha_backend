package com.vayurathaEcom.vayuecom.service.mobiletest;
import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestReviewDtos.AttemptReviewResponse;
import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestReviewDtos.ReviewQuestion;
import com.vayurathaEcom.vayuecom.enitity.MobileTestAttempt;
import com.vayurathaEcom.vayuecom.enitity.MobileTestAttempt.AttemptStatus;
import com.vayurathaEcom.vayuecom.enitity.MobileTestQuestion;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestAttemptRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestQuestionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MobileTestReviewService {

    private final MobileTestAttemptRepository attempts;
    private final MobileTestQuestionRepository questions;
    private final UserLookup userLookup;

    @Transactional(readOnly = true)
    public AttemptReviewResponse review(Long attemptId) {
        MobileTestAttempt attempt = attempts.findById(attemptId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam attempt not found"));

        List<Long> servedIds = parseIds(attempt.getQuestionIds());
        Map<Long, MobileTestQuestion> byId = questions.findAllById(servedIds).stream()
                .collect(Collectors.toMap(MobileTestQuestion::getId, Function.identity()));
        Map<Long, String> answers = attempt.getAnswers();

        List<ReviewQuestion> items = new ArrayList<>();
        int correctCount = 0;
        int wrongCount = 0;
        int unansweredCount = 0;
        int number = 1;

        for (Long questionId : servedIds) {
            MobileTestQuestion q = byId.get(questionId);
            if (q == null) {
                continue;
            }
            String selected = answers.get(questionId);
            boolean answered = selected != null && !selected.isBlank();
            boolean isCorrect = answered && q.getCorrectAnswer().equals(selected);

            if (!answered) {
                unansweredCount++;
            } else if (isCorrect) {
                correctCount++;
            } else {
                wrongCount++;
            }

            items.add(new ReviewQuestion(
                    number++,
                    q.getId(),
                    q.getQuestion(),
                    q.getOptionA(),
                    q.getOptionB(),
                    q.getOptionC(),
                    q.getOptionD(),
                    answered ? selected : null,
                    q.getCorrectAnswer(),
                    answered,
                    isCorrect,
                    q.getCategory(),
                    q.getDifficulty()));
        }

        Long timeTakenSeconds = null;
        if (attempt.getStatus() == AttemptStatus.SUBMITTED
                && attempt.getStartedAt() != null
                && attempt.getSubmittedAt() != null) {
            timeTakenSeconds = Math.max(0L,
                    Duration.between(attempt.getStartedAt(), attempt.getSubmittedAt()).getSeconds());
        }

        UserLookup.UserInfo user = userLookup.findAll(List.of(attempt.getUserId())).get(attempt.getUserId());

        return new AttemptReviewResponse(
                attempt.getId(),
                attempt.getUserId(),
                user != null ? user.name() : "User #" + attempt.getUserId(),
                user != null ? user.email() : null,
                user != null ? user.mobile() : null,
                attempt.getTest().getTitle(),
                attempt.getStatus().name(),
                attempt.getScore(),
                attempt.getTotalQuestions(),
                correctCount,
                wrongCount,
                unansweredCount,
                attempt.getPercentage(),
                timeTakenSeconds,
                attempt.getStartedAt(),
                attempt.getSubmittedAt(),
                attempt.getCouponCode(),
                items);
    }

    private List<Long> parseIds(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(",")).map(String::trim).map(Long::valueOf).toList();
    }
}