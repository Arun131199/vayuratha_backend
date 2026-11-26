package com.vayurathaEcom.vayuecom.DTO.mobiletest;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

public final class MobileTestReviewDtos {

    private MobileTestReviewDtos() {
    }

    public record ReviewQuestion(
            int number,
            Long questionId,
            String question,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String selected,
            String correct,
            boolean answered,
            @JsonProperty("isCorrect") boolean isCorrect,
            String category,
            String difficulty
    ) {
    }

    public record AttemptReviewResponse(
            Long attemptId,
            Long userId,
            String userName,
            String email,
            String mobile,
            String testTitle,
            String status,
            Integer score,
            Integer totalQuestions,
            int correctCount,
            int wrongCount,
            int unansweredCount,
            Double percentage,
            Long timeTakenSeconds,
            Instant startedAt,
            Instant submittedAt,
            String couponCode,
            List<ReviewQuestion> questions
    ) {
    }
}