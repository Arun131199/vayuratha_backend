package com.vayurathaEcom.vayuecom.DTO.booking;

import java.math.BigDecimal;
import java.util.List;

public final class BookingRescheduleDtos {
    private BookingRescheduleDtos() {}

    /** @param date yyyy-MM-dd */
    public record DayOption(String date, List<String> slots) {}

    public record RescheduleOptions(
            Long bookingId,
            String currentDate,
            String currentSlot,
            boolean canReschedule,
            String blockedReason,
            BigDecimal fee,
            int usedCount,
            int maxCount,
            boolean pilotAssigned,
            String note,
            List<DayOption> days
    ) {}

    /** @param date yyyy-MM-dd */
    public record RescheduleRequest(String date, String slot) {}

    public record ConfirmRequest(String razorpayOrderId) {}

    public record PaymentOrder(String orderId, long amount, String currency, String keyId) {}

    public record RescheduleResult(Long bookingId, String bookingDate, String slotTime, String message) {}
}
