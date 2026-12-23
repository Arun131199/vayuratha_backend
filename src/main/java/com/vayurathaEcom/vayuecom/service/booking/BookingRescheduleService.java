package com.vayurathaEcom.vayuecom.service.booking;

import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.Refund;
import com.vayurathaEcom.vayuecom.DTO.booking.BookingRescheduleDtos.*;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceReschedule;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.repository.ServiceEnrollmentRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobDeclineRepository;
import com.vayurathaEcom.vayuecom.repository.services.ServiceRescheduleRepository;
import com.vayurathaEcom.vayuecom.service.pilot.PilotJobService;
import com.vayurathaEcom.vayuecom.service.pilot.PilotNotificationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Moves a service booking to another date and slot. The booking, its payment and its OTP stay the same.
 * Customer rules: first change free, second one with a fee, none after that; not close to the slot.
 * If the slot passed without any pilot it is not the customer's fault: that change is free and not counted.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingRescheduleService {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    /** The way the customer app writes booking dates. */
    private static final DateTimeFormatter APP_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter APP_SLOT = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter ANY_SLOT = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private static final String AWAITING = "AWAITING_PAYMENT";
    private static final String DONE = "DONE";
    private static final String REJECTED = "REJECTED";
    private static final String EXPIRED = "EXPIRED";
    private static final String PENDING = "PENDING";
    private static final String PROCESSED = "PROCESSED";
    private static final String FAILED = "FAILED";
    private static final int MAX_REFUND_ATTEMPTS = 3;

    private final ServiceEnrollmentRepository bookingRepository;
    private final ServiceRescheduleRepository rescheduleRepository;
    private final PilotJobDeclineRepository declineRepository;
    private final PilotNotificationService notificationService;
    private final BookingCancelService cancelService;
    private final BookingSlots slots;
    private final RazorpayClient razorpayClient;
    private final EntityManager entityManager;
    private final PlatformTransactionManager transactionManager;

    @Value("${razorpay.key-id}")
    private String razorpayKeyId;

    @Value("${booking.reschedule.max-count:2}")
    private int maxCount;

    /** Fee (₹) from the second change on. The first one is free. */
    @Value("${booking.reschedule.fee:100}")
    private BigDecimal repeatFee;

    @Value("${booking.reschedule.min-hours:4}")
    private int minHours;

    @Value("${booking.reschedule.max-days:30}")
    private int maxDays;

    /** What the customer may do right now. */
    private record Rule(String blocked, BigDecimal fee, boolean counted, String note) {}

    private record Moved(ServiceEnrollment booking, ServiceReschedule change, Long releasedPilotId) {}

    // ---- Options ----

    public RescheduleOptions options(String email, Long bookingId) {
        ServiceEnrollment e = own(email, bookingId);
        return toOptions(e, customerRule(e), minHours);
    }

    public RescheduleOptions adminOptions(Long bookingId) {
        ServiceEnrollment e = bookingRepository.findById(bookingId).orElseThrow(BookingRescheduleService::notFound);
        return toOptions(e, new Rule(closedReason(e), BigDecimal.ZERO, false, ""), 0);
    }

    public List<ServiceReschedule> history(Long bookingId) {
        return rescheduleRepository.findByEnrollmentIdAndStatusInOrderByIdDesc(bookingId, List.of(DONE, REJECTED));
    }

    private RescheduleOptions toOptions(ServiceEnrollment e, Rule rule, int hours) {
        return new RescheduleOptions(e.getId(), e.getBookingDate(), e.getSlotTime(), rule.blocked() == null, rule.blocked(),
                rule.fee(), used(e), maxCount, e.getAssignedPilotId() != null, rule.note(),
                rule.blocked() == null ? days(e, hours) : List.of());
    }

    private List<DayOption> days(ServiceEnrollment e, int hours) {
        LocalDateTime current = slotStart(e);
        LocalDateTime earliest = now().plusHours(hours);
        LocalDate today = now().toLocalDate();
        List<DayOption> out = new ArrayList<>();
        for (int i = 0; i <= maxDays; i++) {
            LocalDate day = today.plusDays(i);
            List<String> free = slots.times().stream()
                    .filter(s -> {
                        LocalDateTime at = day.atTime(parseSlot(s));
                        return at.isAfter(earliest) && !at.equals(current);
                    }).toList();
            if (!free.isEmpty()) out.add(new DayOption(day.toString(), free));
        }
        return out;
    }

    private Rule customerRule(ServiceEnrollment e) {
        String closed = closedReason(e);
        if (closed != null) return blocked(closed);

        LocalDateTime slot = slotStart(e);
        if (slot == null) return blocked("Please contact support to change this booking");

        if (!slot.isAfter(now())) {
            return e.getAssignedPilotId() != null
                    ? blocked("The booked time has passed. Please contact support to change this booking")
                    : new Rule(null, BigDecimal.ZERO, false, "We could not find a pilot in time. Choose a new date for free.");
        }
        if (slot.isBefore(now().plusHours(minHours))) {
            return blocked("You can change the date only up to " + minHours + " hours before the booked time");
        }
        if (used(e) >= maxCount) {
            return blocked("You have already changed this booking " + maxCount + " times. Please contact support");
        }
        if (used(e) == 0) {
            return new Rule(null, BigDecimal.ZERO, true, repeatFee.signum() > 0 && maxCount > 1
                    ? "This change is free. The next one will cost ₹" + repeatFee.toPlainString() + "."
                    : "This change is free.");
        }
        return new Rule(null, repeatFee, true, "A fee of ₹" + repeatFee.toPlainString()
                + " applies because you already changed this booking once. It is not refunded if you cancel later.");
    }

    private static Rule blocked(String reason) {
        return new Rule(reason, BigDecimal.ZERO, false, "");
    }

    private static String closedReason(ServiceEnrollment e) {
        EnrollmentStatus s = e.getStatus();
        PilotJobStatus job = e.getPilotJobStatus();
        if (e.getCancelledAt() != null || s == EnrollmentStatus.CANCELLED) return "This booking is cancelled";
        if (s == EnrollmentStatus.COMPLETED || e.getJobCompletedAt() != null || job == PilotJobStatus.COMPLETED) {
            return "This service is already completed";
        }
        if (s == EnrollmentStatus.REJECTED || s == EnrollmentStatus.DROPPED) return "This booking is closed";
        if (e.getJobStartedAt() != null || job == PilotJobStatus.IN_PROGRESS) return "The service has already started";
        if (job == PilotJobStatus.ARRIVED) return "The pilot has already reached the location. Please contact support";
        return null;
    }

    // ---- Free and admin changes ----

    public RescheduleResult rescheduleFree(String email, Long bookingId, RescheduleRequest req) {
        own(email, bookingId);
        return change(bookingId, () -> {
            ServiceEnrollment e = lock(bookingId);
            Rule rule = customerRule(e);
            if (rule.blocked() != null) throw conflict(rule.blocked());
            if (rule.fee().signum() > 0) throw conflict("A fee of ₹" + rule.fee().toPlainString() + " applies to this change");
            LocalDateTime to = requireSlot(e, req, minHours);
            return apply(e, row(e, to, "CUSTOMER", email, BigDecimal.ZERO), rule.counted(), true);
        });
    }

    public RescheduleResult rescheduleByAdmin(String adminEmail, Long bookingId, RescheduleRequest req) {
        return change(bookingId, () -> {
            ServiceEnrollment e = lock(bookingId);
            String closed = closedReason(e);
            if (closed != null) throw conflict(closed);
            return apply(e, row(e, requireSlot(e, req, 0), "ADMIN", adminEmail, BigDecimal.ZERO), false, false);
        });
    }

    private RescheduleResult change(Long bookingId, Supplier<Moved> work) {
        Moved m = tx(work);
        tell(m);
        return new RescheduleResult(bookingId, m.change().getNewDate(), m.change().getNewSlot(), movedMessage(m.change()));
    }

    // ---- Change with a fee ----

    public PaymentOrder createPaymentOrder(String email, Long bookingId, RescheduleRequest req) {
        ServiceEnrollment e = own(email, bookingId);
        Rule rule = customerRule(e);
        if (rule.blocked() != null) throw conflict(rule.blocked());
        if (rule.fee().signum() == 0) throw conflict("This change is free, no payment is needed");
        LocalDateTime to = requireSlot(e, req, minHours);

        long amount = rule.fee().movePointRight(2).longValueExact();
        String orderId;
        try {
            orderId = text(razorpayClient.orders.create(new JSONObject()
                    .put("amount", amount).put("currency", "INR")
                    .put("receipt", "srv_resch_" + bookingId + "_" + System.currentTimeMillis())).get("id"));
        } catch (Exception ex) {
            log.error("Could not create the reschedule payment for booking {}: {}", bookingId, ex.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "We could not start the payment. Please try again");
        }
        ServiceReschedule r = row(e, to, "CUSTOMER", email, rule.fee());
        r.setStatus(AWAITING);
        r.setRazorpayOrderId(orderId);
        rescheduleRepository.save(r);
        return new PaymentOrder(orderId, amount, "INR", razorpayKeyId);
    }

    public RescheduleResult confirmPaid(String email, Long bookingId, String razorpayOrderId) {
        own(email, bookingId);
        ServiceReschedule r = rescheduleRepository.findByRazorpayOrderIdAndEnrollmentId(razorpayOrderId, bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found for this booking"));
        if (AWAITING.equals(r.getStatus())) {
            String paymentId = null;
            try {
                paymentId = paidPayment(r);
            } catch (Exception ex) {
                log.warn("Could not check reschedule payment {}: {}", razorpayOrderId, ex.getMessage());
            }
            if (paymentId == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "We are still confirming your payment. "
                        + "Please do not pay again. Your new date will show in My Bookings in a few minutes");
            }
            r = settle(r.getId(), paymentId);
        }
        if (!DONE.equals(r.getStatus())) {
            throw conflict("Your booking could not be moved: " + r.getFailureReason() + ". Your ₹"
                    + r.getFee().stripTrailingZeros().toPlainString() + " will be refunded in 5–7 working days");
        }
        return new RescheduleResult(bookingId, r.getNewDate(), r.getNewSlot(), movedMessage(r));
    }

    /** Asks Razorpay, never the app, whether this order was paid. */
    private String paidPayment(ServiceReschedule r) throws Exception {
        long expected = r.getFee().movePointRight(2).longValueExact();
        for (Payment p : razorpayClient.orders.fetchPayments(r.getRazorpayOrderId())) {
            String status = text(p.get("status"));
            if (("captured".equals(status) || "authorized".equals(status)) && number(p.get("amount")) >= expected) {
                return text(p.get("id"));
            }
        }
        return null;
    }

    /** The fee is paid: move the booking, or mark the fee for refund when it can't be moved any more. */
    private ServiceReschedule settle(Long rescheduleId, String paymentId) {
        Long bookingId = rescheduleRepository.findById(rescheduleId).orElseThrow().getEnrollmentId();
        Moved[] moved = new Moved[1];
        ServiceReschedule result = tx(() -> {
            ServiceEnrollment e = lock(bookingId);
            ServiceReschedule r = entityManager.find(ServiceReschedule.class, rescheduleId);
            entityManager.refresh(r); // the app and the timer may both be here; the booking lock makes one wait
            if (!AWAITING.equals(r.getStatus())) return r;
            r.setPaymentId(paymentId);

            String problem = closedReason(e);
            LocalDateTime to = at(r.getNewDate(), r.getNewSlot());
            if (problem == null && used(e) >= maxCount) problem = "It was already changed " + maxCount + " times";
            if (problem == null && !to.isAfter(now())) problem = "The new time has already passed";
            if (problem == null && to.equals(slotStart(e))) problem = "It is already on this date and time";
            if (problem != null) {
                r.setStatus(REJECTED);
                r.setFailureReason(problem);
                r.setRefundStatus(PENDING);
                return r;
            }
            r.setOldDate(e.getBookingDate());
            r.setOldSlot(e.getSlotTime());
            moved[0] = apply(e, r, true, true);
            return r;
        });
        if (moved[0] != null) tell(moved[0]);
        if (PENDING.equals(result.getRefundStatus())) refundQuietly(rescheduleId, false);
        return result;
    }

    /** Finds paid fees when the app closed before it could confirm, and refunds that did not go through. */
    @Scheduled(fixedDelayString = "${booking.reschedule.sync-ms:600000}", initialDelay = 180000)
    public void sync() {
        syncOlderThan(LocalDateTime.now().minusMinutes(10));
    }

    void syncOlderThan(LocalDateTime before) {
        for (Long id : rescheduleRepository.findUnsettled(before)) {
            try {
                ServiceReschedule r = rescheduleRepository.findById(id).orElseThrow();
                String paymentId = paidPayment(r);
                if (paymentId != null) {
                    settle(id, paymentId);
                } else if (r.getCreatedAt().isBefore(LocalDateTime.now().minusHours(24))) {
                    r.setStatus(EXPIRED);
                    rescheduleRepository.save(r);
                }
            } catch (Exception ex) {
                log.warn("Reschedule payment {} will be checked again: {}", id, ex.getMessage());
            }
        }
        rescheduleRepository.findRefundsToSync(MAX_REFUND_ATTEMPTS).forEach(id -> refundQuietly(id, false));
    }

    // ---- Refund of a fee that was paid for nothing ----

    public void retryRefund(Long bookingId, Long rescheduleId) {
        ServiceReschedule r = rescheduleRepository.findById(rescheduleId)
                .filter(x -> x.getEnrollmentId().equals(bookingId)).orElseThrow(BookingRescheduleService::notFound);
        if (!FAILED.equals(r.getRefundStatus())) throw conflict("This change has no failed refund to retry");
        refundQuietly(rescheduleId, true);
    }

    private void refundQuietly(Long rescheduleId, boolean manual) {
        try {
            tx(() -> {
                ServiceReschedule r = entityManager.find(ServiceReschedule.class, rescheduleId);
                entityManager.refresh(r, LockModeType.PESSIMISTIC_WRITE);
                boolean open = PENDING.equals(r.getRefundStatus())
                        || (FAILED.equals(r.getRefundStatus()) && (manual || r.getRefundAttempts() < MAX_REFUND_ATTEMPTS));
                if (open) refund(r);
                return null;
            });
        } catch (Exception ex) {
            log.warn("Reschedule fee refund {} will be tried again: {}", rescheduleId, ex.getMessage());
        }
    }

    private void refund(ServiceReschedule r) {
        try {
            if (r.getRefundId() != null) {
                setRefund(r, text(razorpayClient.payments.fetchRefund(r.getRefundId()).get("status")));
                return;
            }
            r.setRefundAttempts(r.getRefundAttempts() + 1);
            Payment payment = razorpayClient.payments.fetch(r.getPaymentId());
            long left = number(payment.get("amount")) - number(payment.get("amount_refunded"));
            if (left <= 0) { // an earlier try worked but its answer was lost
                setRefund(r, "processed");
                return;
            }
            Refund refund = razorpayClient.payments.refund(r.getPaymentId(), new JSONObject().put("amount", left).put("speed", "normal")
                    .put("notes", new JSONObject().put("reason", "Reschedule fee, booking " + r.getEnrollmentId())));
            r.setRefundId(text(refund.get("id")));
            setRefund(r, text(refund.get("status")));
        } catch (Exception ex) {
            log.error("Reschedule fee refund failed for booking {}: {}", r.getEnrollmentId(), ex.getMessage());
            if (r.getRefundId() == null) r.setRefundStatus(FAILED);
        }
    }

    private static void setRefund(ServiceReschedule r, String razorpayStatus) {
        switch (razorpayStatus) {
            case "processed" -> r.setRefundStatus(PROCESSED);
            case "failed" -> {
                r.setRefundStatus(FAILED);
                r.setRefundId(null); // allows a new refund
            }
            default -> r.setRefundStatus(PENDING);
        }
    }

    // ---- The change itself ----

    /** Call with the booking locked. The old pilot may be busy on the new date, so the job opens to all pilots again. */
    private Moved apply(ServiceEnrollment e, ServiceReschedule r, boolean counted, boolean byCustomer) {
        Long oldPilot = e.getAssignedPilotId();
        r.setReleasedPilotName(e.getAssignedPilotName());
        r.setStatus(DONE);
        r.setDoneAt(LocalDateTime.now());
        rescheduleRepository.save(r);

        // Moving the date must not be a way around the cancellation fee
        if (byCustomer) e.setRescheduleCancelFee(cancelService.fee(e, null));
        if (counted) e.setRescheduleCount(used(e) + 1);
        e.setBookingDate(r.getNewDate());
        e.setSlotTime(r.getNewSlot());
        e.setAssignedPilotId(null);
        e.setAssignedPilotName(null);
        e.setAssignedPilotPhone(null);
        e.setPilotJobStatus(null);
        e.setPilotPayout(null);
        e.setPilotAssignedAt(null);
        e.setPilotLat(null);
        e.setPilotLng(null);
        e.setPilotCurrentArea(null);
        e.setPilotLocationUpdatedAt(null);
        e.setStartOtpAttempts(0);
        bookingRepository.save(e);
        declineRepository.deleteByEnrollmentId(e.getId()); // the new date may suit pilots who said no
        log.info("Booking {} moved from {} {} to {} {} by {}", e.getServiceEnrollmentId(), r.getOldDate(), r.getOldSlot(),
                r.getNewDate(), r.getNewSlot(), r.getChangedBy());
        return new Moved(e, r, oldPilot);
    }

    private void tell(Moved m) {
        notificationService.customerBookingRescheduled(m.booking());
        notificationService.pilotJobRescheduled(m.releasedPilotId(), m.booking());
        notificationService.pilotsNewJob(m.booking());
    }

    private static String movedMessage(ServiceReschedule r) {
        return "Your booking is now on " + r.getNewDate() + ", " + r.getNewSlot();
    }

    // ---- Helpers ----

    private <T> T tx(Supplier<T> work) {
        return new TransactionTemplate(transactionManager).execute(s -> work.get());
    }

    private ServiceEnrollment own(String email, Long id) {
        return bookingRepository.findById(id)
                .filter(x -> x.getEmail() != null && x.getEmail().equalsIgnoreCase(email))
                .orElseThrow(BookingRescheduleService::notFound);
    }

    /** Waits for a pilot accepting or a customer cancelling at the same moment, then reads the latest state. */
    private ServiceEnrollment lock(Long id) {
        ServiceEnrollment e = bookingRepository.findById(id).orElseThrow(BookingRescheduleService::notFound);
        entityManager.refresh(e, LockModeType.PESSIMISTIC_WRITE);
        return e;
    }

    private LocalDateTime requireSlot(ServiceEnrollment e, RescheduleRequest req, int hours) {
        boolean offered = req != null && days(e, hours).stream()
                .anyMatch(d -> d.date().equals(req.date()) && d.slots().contains(req.slot()));
        if (!offered) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This date and time is not available. Please choose another one");
        return LocalDate.parse(req.date()).atTime(parseSlot(req.slot()));
    }

    private static ServiceReschedule row(ServiceEnrollment e, LocalDateTime to, String by, String email, BigDecimal fee) {
        return ServiceReschedule.builder()
                .enrollmentId(e.getId()).oldDate(e.getBookingDate()).oldSlot(e.getSlotTime())
                .newDate(to.format(APP_DATE)).newSlot(to.format(APP_SLOT))
                .changedBy(by).changedByEmail(email).fee(fee.setScale(2, RoundingMode.HALF_UP))
                .createdAt(LocalDateTime.now()).build();
    }

    /** Start of the booking in Indian time, or null when the date or slot cannot be read. */
    public static LocalDateTime slotStart(ServiceEnrollment e) {
        try {
            return at(e.getBookingDate(), e.getSlotTime());
        } catch (RuntimeException ex) {
            return null; // typed by hand or imported in another form
        }
    }

    private static LocalDateTime at(String date, String slot) {
        LocalDate day = PilotJobService.parseDate(date);
        if (day == null) throw new IllegalArgumentException("Unknown date " + date);
        return day.atTime(parseSlot(slot));
    }

    private static LocalTime parseSlot(String slot) {
        return LocalTime.parse(slot.trim().replaceAll("[\\s\\u00A0\\u202F]+", " ").toUpperCase(Locale.ENGLISH), ANY_SLOT);
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(IST);
    }

    private static int used(ServiceEnrollment e) {
        return e.getRescheduleCount() == null ? 0 : e.getRescheduleCount();
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found");
    }

    private static long number(Object v) {
        return v instanceof Number n ? n.longValue() : 0;
    }

    private static String text(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}
