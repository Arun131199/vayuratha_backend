package com.vayurathaEcom.vayuecom.service.booking;

import com.razorpay.RazorpayClient;
import com.razorpay.Refund;
import com.vayurathaEcom.vayuecom.DTO.booking.BookingCancelDtos.*;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.repository.ServiceEnrollmentRepository;
import com.vayurathaEcom.vayuecom.service.pilot.PilotNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingCancelService {
    public static final String REFUND_NA = "NOT_APPLICABLE";
    public static final String REFUND_PENDING = "PENDING";
    public static final String REFUND_PROCESSED = "PROCESSED";
    public static final String REFUND_FAILED = "FAILED";
    private static final int MAX_REFUND_ATTEMPTS = 3;

    private static final List<CancelReason> REASONS_BEFORE_PILOT = List.of(
            new CancelReason("CHANGE_OF_PLANS", "My plans changed", false),
            new CancelReason("WRONG_DATE_TIME", "Booked the wrong date / time", false),
            new CancelReason("WRONG_ADDRESS", "Wrong location or address", false),
            new CancelReason("WEATHER", "Bad weather expected", false),
            new CancelReason("FOUND_ALTERNATIVE", "Found another service provider", false),
            new CancelReason("PRICE_HIGH", "Price is too high", false),
            new CancelReason("OTHER", "Other", true)
    );

    private static final List<CancelReason> REASONS_PILOT_SIDE = List.of(
            new CancelReason("PILOT_DELAYED", "Pilot is taking too long", false),
            new CancelReason("PILOT_NOT_REACHABLE", "Couldn't contact the pilot", false),
            new CancelReason("PILOT_ASKED", "Pilot asked me to cancel", false)
    );

    private static final Set<String> FEE_WAIVED = Set.of("PILOT_DELAYED", "PILOT_NOT_REACHABLE", "PILOT_ASKED");

    private final ServiceEnrollmentRepository repository;
    private final PilotNotificationService notificationService;

    @Value("${razorpay.key-id}")
    private String razorpayKeyId;

    @Value("${razorpay.key-secret}")
    private String razorpayKeySecret;

    /** Pilot assign aagi indha minutes kulla cancel panna fee illa. */
    @Value("${booking.cancel.free-window-minutes:5}")
    private long freeWindowMinutes;

    /** Window apram cancel panna pidikka vendiya fee (₹). 0 vachaa eppovume full refund. */
    @Value("${booking.cancel.fee-after-assign:50}")
    private BigDecimal feeAfterAssign;

    @Transactional(readOnly = true)
    public CancelPreview preview(String customerEmail, Long bookingId) {
        ServiceEnrollment e = ownBooking(customerEmail, bookingId);
        String blocked = blockedReason(e);
        boolean pilot = e.getAssignedPilotId() != null;
        BigDecimal paid = paidAmount(e);
        BigDecimal fee = blocked == null ? fee(e, null) : BigDecimal.ZERO;
        BigDecimal refund = paid.subtract(fee).max(BigDecimal.ZERO);

        return new CancelPreview(e.getId(), e.getServiceEnrollmentId(), blocked == null, blocked,
                paid, fee, refund, pilot, policyNote(e, fee), reasons(pilot));
    }

    @Transactional
    public CancelResult cancelByCustomer(String customerEmail, Long bookingId, CancelRequest req) {
        ServiceEnrollment e = ownBooking(customerEmail, bookingId);
        String blocked = blockedReason(e);
        if (blocked != null) throw new ResponseStatusException(HttpStatus.CONFLICT, blocked);


        LocalDateTime now = LocalDateTime.now();
        if (repository.lockForCancel(bookingId, now) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking is already cancelled");
        }
        e = repository.findById(bookingId).orElseThrow();
        blocked = blockedReason(e);
        if (blocked != null) throw new ResponseStatusException(HttpStatus.CONFLICT, blocked);

        boolean pilot = e.getAssignedPilotId() != null;
        String code = req == null || req.reasonCode() == null ? "" : req.reasonCode().trim().toUpperCase();
        CancelReason reason = reasons(pilot).stream().filter(r -> r.code().equals(code)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a reason for cancelling"));

        String comment = req.comment() == null ? "" : req.comment().trim();
        if (reason.needsComment() && comment.length() < 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please tell us why you are cancelling");
        }
        if (comment.length() > 400) comment = comment.substring(0, 400);

        BigDecimal paid = paidAmount(e);
        BigDecimal fee = fee(e, code);
        BigDecimal refund = paid.subtract(fee).max(BigDecimal.ZERO);

        e.setStatus(EnrollmentStatus.CANCELLED);
        if (pilot) e.setPilotJobStatus(PilotJobStatus.CANCELLED);
        e.setCancelledAt(now);
        e.setCancelledBy("CUSTOMER");
        e.setCancelReasonCode(code);
        e.setCancelReasonText(comment.isEmpty() ? reason.label() : reason.label() + " — " + comment);
        e.setCancellationFee(fee);
        e.setRefundAmount(refund);
        e.setRefundAttempts(0);
        e.setRefundStatus(refund.signum() > 0 ? REFUND_PENDING : REFUND_NA);
        repository.save(e);

        if (refund.signum() > 0) startRefund(e);

        notificationService.customerBookingCancelled(e);
        if (pilot) notificationService.pilotJobCancelled(e);

        log.info("Booking {} cancelled by customer ({}). Paid ₹{} fee ₹{} refund ₹{} -> {}",
                e.getServiceEnrollmentId(), code, paid, fee, refund, e.getRefundStatus());

        return toResult(e);
    }

    @Transactional
    public CancelResult retryRefund(Long bookingId) {
        ServiceEnrollment e = repository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        if (e.getStatus() != EnrollmentStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Booking is not cancelled");
        }
        if (!REFUND_FAILED.equals(e.getRefundStatus()) || e.getRefundId() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refund is " + e.getRefundStatus() + ", nothing to retry");
        }
        e.setRefundStatus(REFUND_PENDING);
        startRefund(e);
        return toResult(e);
    }

    @Scheduled(fixedDelayString = "${booking.refund.sync-ms:1800000}", initialDelay = 120000)
    @Transactional
    public void syncRefunds() {
        List<ServiceEnrollment> list = repository.findByStatusAndRefundStatusIn(
                EnrollmentStatus.CANCELLED, List.of(REFUND_PENDING, REFUND_FAILED));
        for (ServiceEnrollment e : list) {
            try {
                if (e.getRefundId() != null) {
                    pollRefund(e);
                } else if (attempts(e) < MAX_REFUND_ATTEMPTS) {
                    startRefund(e); // Razorpay la refund create aagave illa -> thirumba try
                }
            } catch (Exception ex) {
                log.warn("Refund sync failed for booking {}: {}", e.getId(), ex.getMessage());
            }
        }
    }

    private void startRefund(ServiceEnrollment e) {
        if (e.getRefundId() != null) return; // already Razorpay la create aagiduchu
        String paymentId = e.getPaymentReference();
        e.setRefundAttempts(attempts(e) + 1);

        if (paymentId == null || !paymentId.startsWith("pay_")) {
            e.setRefundStatus(REFUND_FAILED);
            e.setRefundFailureReason("No Razorpay payment id on this booking. Refund manually.");
            repository.save(e);
            return;
        }
        try {
            RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
            JSONObject body = new JSONObject();
            body.put("amount", paise(e.getRefundAmount()));
            body.put("speed", "normal");
            JSONObject notes = new JSONObject();
            notes.put("booking", e.getServiceEnrollmentId());
            notes.put("reason", e.getCancelReasonCode() == null ? "" : e.getCancelReasonCode());
            body.put("notes", notes);

            Refund refund = client.payments.refund(paymentId, body);
            e.setRefundId(String.valueOf((Object) refund.get("id")));
            applyRazorpayStatus(e, String.valueOf((Object) refund.get("status")), false);
            e.setRefundFailureReason(null);
        } catch (Exception ex) {
            log.error("Razorpay refund failed for booking {}: {}", e.getServiceEnrollmentId(), ex.getMessage());
            e.setRefundStatus(REFUND_FAILED);
            e.setRefundFailureReason(shorten(ex.getMessage()));
            if (attempts(e) >= MAX_REFUND_ATTEMPTS) notificationService.customerRefundUpdate(e, false);
        }
        repository.save(e);
    }

    private void pollRefund(ServiceEnrollment e) throws Exception {
        RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
        Refund refund = client.refunds.fetch(e.getRefundId());
        applyRazorpayStatus(e, String.valueOf((Object) refund.get("status")), true);
        repository.save(e);
    }

    private void applyRazorpayStatus(ServiceEnrollment e, String rzpStatus, boolean notify) {
        String s = rzpStatus == null ? "" : rzpStatus.toLowerCase();
        switch (s) {
            case "processed" -> {
                boolean changed = !REFUND_PROCESSED.equals(e.getRefundStatus());
                e.setRefundStatus(REFUND_PROCESSED);
                e.setRefundedAt(LocalDateTime.now());
                e.setPaymentStatus("REFUNDED");
                if (notify && changed) notificationService.customerRefundUpdate(e, true);
            }
            case "failed" -> {
                e.setRefundStatus(REFUND_FAILED);
                e.setRefundFailureReason("Razorpay marked the refund as failed");
                e.setRefundId(null); // pudhu refund create panna allow
                if (notify) notificationService.customerRefundUpdate(e, false);
            }
            default -> e.setRefundStatus(REFUND_PENDING);
        }
    }

    private ServiceEnrollment ownBooking(String email, Long id) {
        return repository.findById(id)
                .filter(x -> x.getEmail() != null && x.getEmail().equalsIgnoreCase(email))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
    }

    private static String blockedReason(ServiceEnrollment e) {
        if (e.getStatus() == EnrollmentStatus.CANCELLED) return "This booking is already cancelled";
        if (e.getStatus() == EnrollmentStatus.COMPLETED || e.getJobCompletedAt() != null) return "This service is already completed";
        if (e.getStatus() == EnrollmentStatus.REJECTED || e.getStatus() == EnrollmentStatus.DROPPED) return "This booking is closed";
        if (e.getJobStartedAt() != null) return "The service has already started, so it can't be cancelled";
        PilotJobStatus st = e.getPilotJobStatus();
        if (st == PilotJobStatus.ARRIVED || st == PilotJobStatus.IN_PROGRESS) {
            return "Your pilot has already reached your location. Please contact support to cancel.";
        }
        if (st == PilotJobStatus.COMPLETED) return "This service is already completed";
        return null;
    }

    BigDecimal fee(ServiceEnrollment e, String reasonCode) {
        if (reasonCode != null && e.getAssignedPilotId() != null && FEE_WAIVED.contains(reasonCode)) return BigDecimal.ZERO;
        // Already due when the customer moved the date; a new date does not clear it
        BigDecimal carried = e.getRescheduleCancelFee() == null ? BigDecimal.ZERO : e.getRescheduleCancelFee().min(paidAmount(e));
        return pilotFee(e).max(carried);
    }

    private BigDecimal pilotFee(ServiceEnrollment e) {
        if (e.getAssignedPilotId() == null) return BigDecimal.ZERO;
        if (feeAfterAssign == null || feeAfterAssign.signum() <= 0) return BigDecimal.ZERO;
        LocalDateTime assignedAt = e.getPilotAssignedAt();
        if (assignedAt != null && Duration.between(assignedAt, LocalDateTime.now()).toMinutes() < freeWindowMinutes) {
            return BigDecimal.ZERO;
        }
        return feeAfterAssign.min(paidAmount(e)).setScale(2, RoundingMode.HALF_UP);
    }

    private String policyNote(ServiceEnrollment e, BigDecimal fee) {
        if (paidAmount(e).signum() == 0) return "No payment was made for this booking.";
        if (fee.signum() == 0) {
            if (e.getAssignedPilotId() != null && feeAfterAssign != null && feeAfterAssign.signum() > 0) {
                return "Free cancellation for a few more minutes. You'll get a full refund.";
            }
            return "Free cancellation. You'll get a full refund to your original payment method in 5–7 working days.";
        }
        if (e.getRescheduleCancelFee() != null && e.getRescheduleCancelFee().signum() > 0) {
            return "A cancellation fee of ₹" + fee.setScale(0, RoundingMode.HALF_UP)
                    + " applies because a pilot had already accepted this booking before you changed the date.";
        }
        return "A pilot is already on the way, so a cancellation fee of ₹" + fee.setScale(0, RoundingMode.HALF_UP)
                + " applies. No fee if the pilot is late or asked you to cancel.";
    }

    private static List<CancelReason> reasons(boolean pilotAssigned) {
        if (!pilotAssigned) return REASONS_BEFORE_PILOT;
        List<CancelReason> all = new ArrayList<>(REASONS_PILOT_SIDE);
        all.addAll(REASONS_BEFORE_PILOT);
        return all;
    }

    private static BigDecimal paidAmount(ServiceEnrollment e) {
        boolean paid = "PAID".equalsIgnoreCase(e.getPaymentStatus())
                && e.getPaymentReference() != null && !e.getPaymentReference().isBlank();
        if (!paid || e.getAmount() == null) return BigDecimal.ZERO;
        return e.getAmount().setScale(2, RoundingMode.HALF_UP);
    }

    private static CancelResult toResult(ServiceEnrollment e) {
        String msg = switch (e.getRefundStatus() == null ? REFUND_NA : e.getRefundStatus()) {
            case REFUND_PENDING -> "Booking cancelled. Refund of ₹" + rupees(e.getRefundAmount())
                    + " initiated. It will reach your original payment method in 5–7 working days.";
            case REFUND_PROCESSED -> "Booking cancelled. Refund of ₹" + rupees(e.getRefundAmount()) + " processed.";
            case REFUND_FAILED -> "Booking cancelled. Your refund is being processed by our team.";
            default -> "Booking cancelled.";
        };
        return new CancelResult(e.getId(), e.getServiceEnrollmentId(), e.getStatus().name(), e.getCancellationFee(),
                e.getRefundAmount(), e.getRefundStatus(), e.getRefundId(), msg);
    }

    private static int attempts(ServiceEnrollment e) {
        return e.getRefundAttempts() == null ? 0 : e.getRefundAttempts();
    }

    private static long paise(BigDecimal amount) {
        return amount.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static String rupees(BigDecimal v) {
        return v == null ? "0" : v.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    private static String shorten(String s) {
        if (s == null) return "Refund failed";
        return s.length() > 480 ? s.substring(0, 480) : s;
    }
}
