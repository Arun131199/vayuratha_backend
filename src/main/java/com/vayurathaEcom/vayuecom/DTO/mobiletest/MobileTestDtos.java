package com.vayurathaEcom.vayuecom.DTO.mobiletest;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class MobileTestDtos {

    private MobileTestDtos() {
    }


    public record ExamRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 100) String category,
            @NotNull @Min(1) Integer questionCount,
            @NotNull @Min(1) Integer durationMinutes,
            @DecimalMin("0.0") BigDecimal price,
            Instant startTime,
            Instant endTime,
            Boolean isDefaultForNewUsers,
            // true: step 2 of job applications (free, not shown as the paid test)
            Boolean jobTest
    ) {
    }

    public record StatusRequest(@NotBlank String status) {
    }

    public record ExamResponse(
            Long id,
            String title,
            String category,
            Integer questionCount,
            long uploadedQuestions,
            Integer durationMinutes,
            BigDecimal price,
            Instant startTime,
            Instant endTime,
            String status,
            Boolean isDefaultForNewUsers,
            Instant createdAt,
            Boolean jobTest
    ) {
    }

    public record QuestionImportRow(
            String question,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String correct,
            String category,
            String difficulty
    ) {
    }

    public record QuestionImportRequest(
            List<QuestionImportRow> questions,
            Boolean replaceExisting
    ) {
    }

    public record ImportResult(int imported, int skipped, List<String> errors) {
    }

    public record QuestionAdminResponse(
            Long id,
            String question,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String correct,
            String category,
            String difficulty
    ) {
    }

    public record ParticipantResponse(
            Long id,
            Long userId,
            String userName,
            String email,
            String mobile,
            String paymentId,
            String profile,
            @JsonProperty("payment_status") String paymentStatus,
            Long attemptId,
            String attemptStatus,
            Integer score,
            Integer totalQuestions,
            Double percentage,
            Long timeTakenSeconds,
            Instant startedAt,
            Instant submittedAt,
            String couponCode,
            Instant paidAt
    ) {
    }

    // ---------- MOBILE ----------

    public record TestSummary(
            Long id,
            String title,
            String category,
            Integer questionCount,
            Integer durationMinutes,
            BigDecimal price,
            Instant startTime,
            Instant endTime
    ) {
    }

    public record PaymentInitResponse(
            Long paymentId,
            String orderId,
            BigDecimal amount,
            String currency,
            Map<String, Object> gatewayData
    ) {
    }

    public record ConfirmPaymentRequest(
            @NotBlank String orderId,
            @NotBlank String gatewayPaymentId,
            String signature
    ) {
    }

    public record PaymentStatusResponse(Long paymentId, String status) {
    }

    public record QuestionPublic(
            Long id,
            String question,
            String optionA,
            String optionB,
            String optionC,
            String optionD
    ) {
    }

    public record StartAttemptResponse(
            Long attemptId,
            Instant startedAt,
            Instant expiresAt,
            Integer durationMinutes,
            List<QuestionPublic> questions
    ) {
    }

    public record AnswerItem(Long questionId, String selected) {
    }

    public record SubmitRequest(@NotNull List<AnswerItem> answers) {
    }

    public record ResultResponse(
            Long attemptId,
            String status,
            Integer score,
            Integer totalQuestions,
            Double percentage,
            String couponCode,
            Integer discountPercent,
            Instant couponExpiresAt
    ) {
    }

    public record CouponInfo(
            String code,
            Integer discountPercent,
            Instant expiresAt,
            boolean used
    ) {
    }
}