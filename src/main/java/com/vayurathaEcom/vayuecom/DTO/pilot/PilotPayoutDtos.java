package com.vayurathaEcom.vayuecom.DTO.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayout;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayoutAccount;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class PilotPayoutDtos {
    private PilotPayoutDtos() {}

    public record PayoutAccountRequest(
            PilotPayoutAccount.Method method,
            String accountHolderName,
            String accountNumber,
            String confirmAccountNumber,
            String ifsc,
            String upiId,
            String pan
    ) {}

    public record PayoutAccountView(
            PilotPayoutAccount.Method method,
            String accountHolderName,
            String accountNumberMasked,
            String ifsc,
            String upiId,
            String panMasked,
            PilotPayoutAccount.Status status,
            String note,
            LocalDateTime submittedAt,
            LocalDateTime verifiedAt
    ) {}

    public record PayoutItem(
            Long id,
            BigDecimal amount,
            Integer jobCount,
            PilotPayout.Status status,
            String destination,
            String utr,
            String failureReason,
            LocalDateTime createdAt,
            LocalDateTime paidAt
    ) {}

    public record PayoutSummary(
            PayoutAccountView account,
            BigDecimal unpaidAmount,
            int unpaidJobs,
            BigDecimal processingAmount,
            BigDecimal paidTotal,
            LocalDateTime nextPayoutAt,
            List<PayoutItem> payouts
    ) {}

    // ---------------- admin ----------------
    public record AdminPayoutAccount(
            Long pilotId,
            PilotPayoutAccount.Method method,
            String accountHolderName,
            String accountNumber,
            String ifsc,
            String upiId,
            String pan,
            PilotPayoutAccount.Status status,
            String note,
            boolean linkedToRazorpay,
            LocalDateTime submittedAt,
            LocalDateTime verifiedAt
    ) {}

    public record PayoutAccountReviewRequest(PilotPayoutAccount.Status status, String note) {}

    public record AdminPayoutItem(
            Long id,
            Long pilotId,
            String pilotName,
            String pilotMobile,
            BigDecimal amount,
            Integer jobCount,
            PilotPayout.Status status,
            String destination,
            String rzpPayoutId,
            String utr,
            String failureReason,
            String runType,
            LocalDateTime createdAt,
            LocalDateTime paidAt
    ) {}

    public record AdminDueItem(
            Long pilotId,
            String pilotName,
            String pilotMobile,
            BigDecimal unpaidAmount,
            long unpaidJobs,
            PilotPayoutAccount.Status accountStatus,   // null = account add pannala
            boolean payable
    ) {}

    public record AdminPayoutBoard(
            boolean razorpayxEnabled,
            LocalDateTime nextRunAt,
            List<AdminDueItem> due,
            List<AdminPayoutItem> payouts,
            List<AdminPayoutAccount> pendingAccounts
    ) {}

    public record PayoutRunResult(int paidPilots, int skippedPilots, int failedPilots, BigDecimal totalAmount, List<String> messages) {}
}