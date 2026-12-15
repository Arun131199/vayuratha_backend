package com.vayurathaEcom.vayuecom.DTO.booking;

import java.math.BigDecimal;
import java.util.List;

public final class BookingCancelDtos {
    private BookingCancelDtos() {}

    public record CancelReason(String code, String label, boolean needsComment) {}

    public record CancelPreview(
            Long bookingId,
            String bookingCode,
            boolean canCancel,
            String blockedReason,
            BigDecimal paidAmount,
            BigDecimal cancellationFee,
            BigDecimal refundAmount,
            boolean pilotAssigned,
            String policyNote,
            List<CancelReason> reasons
    ) {}

    public record CancelRequest(String reasonCode, String comment) {}

    public record CancelResult(
            Long bookingId,
            String bookingCode,
            String status,
            BigDecimal cancellationFee,
            BigDecimal refundAmount,
            String refundStatus,
            String refundId,
            String message
    ) {}
}