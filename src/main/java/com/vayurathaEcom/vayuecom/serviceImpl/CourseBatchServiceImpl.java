package com.vayurathaEcom.vayuecom.serviceImpl;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import com.vayurathaEcom.vayuecom.DTO.request.CourseBatchRequests;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.CourseBatchResponses;
import com.vayurathaEcom.vayuecom.enitity.CourseBatchSlot;
import com.vayurathaEcom.vayuecom.enitity.course.CourseEnrollment;
import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import com.vayurathaEcom.vayuecom.repository.course.CourseBatchSlotRepository;
import com.vayurathaEcom.vayuecom.repository.course.CourseEnrollmentRepository;
import com.vayurathaEcom.vayuecom.repository.course.CoursesRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.course.CourseBatchService;
import com.vayurathaEcom.vayuecom.service.course.CourseService;
import com.vayurathaEcom.vayuecom.service.EmailService;
import com.vayurathaEcom.vayuecom.service.mobiletest.ScoreCouponServiceImpl;
import com.vayurathaEcom.vayuecom.util.EmailTemplates;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class CourseBatchServiceImpl implements CourseBatchService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final long MAX_GENERATE_DAYS = 366;
    private static final int SEARCH_LIMIT = 20;
    private static final String ADMIN_AUTHORITY = "PERMISSION_COURSE_ENROLLMENT_UPDATE";
    private static final List<EnrollmentStatus> CLOSED_STATUSES =
            List.of(EnrollmentStatus.REJECTED, EnrollmentStatus.DROPPED);

    private static boolean isClosed(EnrollmentStatus status) {
        return status == EnrollmentStatus.REJECTED || status == EnrollmentStatus.DROPPED;
    }

    private final CourseBatchSlotRepository slotRepository;
    private final CourseEnrollmentRepository enrollRepository;
    private final CoursesRepository courseRepository;
    private final UserRepository userRepository;
    private final RazorpayClient razorpayClient;
    private final EmailService emailService;
    private final CourseService courseService;
    private final ScoreCouponServiceImpl scoreCouponService;
    private final com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService promoCoupons;

    @Value("${course.slot-hold-minutes:15}")
    private long holdMinutes;

    @Value("${razorpay.key-id:${RAZORPAY_KEY_ID:}}")
    private String razorpayKeyId;

    @Value("${razorpay.key-secret:${RAZORPAY_KEY_SECRET:}}")
    private String razorpayKeySecret;

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getBatches(Long courseId) {
        LocalDate today = today();
        List<CourseBatchSlot> all = courseId == null
                ? slotRepository.findAllByOrderByStartDateAsc()
                : slotRepository.findByCourse_IdOrderByStartDateAsc(courseId);
        Map<Long, String> names = namesFor(all);

        List<CourseBatchResponses.Batch> batches = all.stream()
                .map(slot -> toResponse(slot, today, names.get(slot.getId())))
                .toList();
        return success(200, "Course batches", batches);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getBatchDetail(Long id) {
        CourseBatchSlot slot = slotRepository.findById(id).orElse(null);
        if (slot == null) {
            return error(404, "Batch not found");
        }

        List<CourseBatchResponses.Student> students = enrollRepository
                .findByBatchSlot_IdOrderByEnrolledAtAsc(id)
                .stream()
                .map(this::toStudentResponse)
                .toList();

        CourseBatchResponses.BatchDetail detail = CourseBatchResponses.BatchDetail.builder()
                .batch(toResponse(slot, today(), nameFor(slot)))
                .students(students)
                .build();
        return success(200, "Course batch detail", detail);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> generateBatches(CourseBatchRequests.GenerateBatches request) {
        CoursesEntity course = courseRepository.findById(request.getCourseId()).orElse(null);
        if (course == null) {
            return error(404, "Course not found");
        }

        LocalDate today = today();
        LocalDate start = request.getStartDate();
        LocalDate end = request.getEndDate();

        if (end.isBefore(start)) {
            return error(400, "End date cannot be before start date");
        }

        if (start.isBefore(today)) {
            return error(400, "Start date cannot be in the past");
        }

        if (ChronoUnit.DAYS.between(start, end) > MAX_GENERATE_DAYS) {
            return error(400, "Date range cannot be more than 1 year");
        }

        int created = 0;
        int skipped = 0;

        List<LocalDate> createdDates = new ArrayList<>();
        Set<YearMonth> affectedMonths = new HashSet<>();
        LocalDate date = start;
        while (!date.isAfter(end)) {
            if (request.getDays().contains(date.getDayOfWeek())) {
                if (slotRepository.existsByCourse_IdAndStartDate(
                        course.getId(), date)) {
                    skipped++;
                } else {
                    CourseBatchSlot slot = CourseBatchSlot.builder()
                            .course(course)
                            .batchName(
                                    date.getMonth()
                                            .getDisplayName(
                                                    TextStyle.SHORT,
                                                    Locale.ENGLISH
                                            )
                                            + " "
                                            + String.format(
                                            "%02d",
                                            date.getDayOfMonth()
                                    )
                            )
                            .startDate(date)
                            .batchDate(date)
                            .maxStudents(request.getMaxStudents())
                            .bookedStudents(0)
                            .status(SlotStatus.AVAILABLE)
                            .build();

                    slotRepository.save(slot);

                    createdDates.add(date);
                    affectedMonths.add(YearMonth.from(date));
                    created++;
                }
            }

            date = date.plusDays(1);
        }

        for (YearMonth month : affectedMonths) {
            renumberBatchNamesForMonth(course.getId(), month);
        }

        CourseBatchResponses.Generated response =
                CourseBatchResponses.Generated.builder()
                        .created(created)
                        .skipped(skipped)
                        .createdDates(createdDates)
                        .build();

        String message = created == 0
                ? "No new batches created. All selected dates already exist."
                : created + " batch(es) created";

        return success(201, message, response);
    }

    private void renumberBatchNamesForMonth(Long courseId, YearMonth month) {
        List<CourseBatchSlot> slots = slotRepository
                .findByCourse_IdAndStartDateBetweenOrderByStartDateAsc(
                        courseId,
                        month.atDay(1),
                        month.atEndOfMonth()
                );

        String monthLabel = month.getMonth().getDisplayName(
                TextStyle.SHORT,
                Locale.ENGLISH
        );

        for (int i = 0; i < slots.size(); i++) {
            CourseBatchSlot slot = slots.get(i);
            String batchName = monthLabel + " " + String.format("%02d", i + 1);
            slot.setBatchName(batchName);
        }
        slotRepository.saveAll(slots);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> createBatch(CourseBatchRequests.CreateBatch request) {
        CoursesEntity course = courseRepository.findById(request.getCourseId()).orElse(null);
        if (course == null) {
            return error(404, "Course not found");
        }
        LocalDate date = request.getStartDate();
        if (date.isBefore(today())) {
            return error(400, "Batch date cannot be in the past");
        }
        if (slotRepository.existsByCourse_IdAndStartDate(
                course.getId(), date)) {
            return error(
                    409,
                    "A batch already exists on this date for this course"
            );
        }
        CourseBatchSlot slot = slotRepository.save(
                CourseBatchSlot.builder()
                        .course(course)
                        .batchName(
                                date.getMonth()
                                        .getDisplayName(
                                                TextStyle.SHORT,
                                                Locale.ENGLISH
                                        )
                                        + " "
                                        + String.format(
                                        "%02d",
                                        date.getDayOfMonth()
                                )
                        )
                        .startDate(date)
                        .batchDate(date)
                        .maxStudents(request.getMaxStudents())
                        .bookedStudents(0)
                        .status(SlotStatus.AVAILABLE)
                        .build()
        );
        YearMonth month = YearMonth.from(date);
        renumberBatchNamesForMonth(course.getId(), month);
        return success(
                201,
                "Batch created",
                toResponse(slot, today(), nameFor(slot))
        );
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateSeats(Long id, CourseBatchRequests.UpdateSeats request) {
        CourseBatchSlot slot = slotRepository.findSlotForUpdate(id).orElse(null);
        if (slot == null) {
            return error(404, "Batch not found");
        }

        if (slot.getStartDate().isBefore(today())) {
            return error(400, "Past batches cannot be edited");
        }

        int newMax = request.getMaxStudents();
        if (newMax < slot.getBookedStudents()) {
            return error(400, slot.getBookedStudents()
                    + " student(s) already booked. Seats cannot be less than that.");
        }

        slot.setMaxStudents(newMax);
        refreshStatus(slot);
        slotRepository.save(slot);

        return success(200, "Seats updated", toResponse(slot, today(), nameFor(slot)));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteBatch(Long id) {
        CourseBatchSlot slot = slotRepository.findSlotForUpdate(id).orElse(null);
        if (slot == null) {
            return error(404, "Batch not found");
        }
        boolean hasStudents = slot.getBookedStudents() > 0 || !enrollRepository
                .findByBatchSlot_IdOrderByEnrolledAtAsc(id)
                .isEmpty();

        if (hasStudents) {
            return error(
                    400,
                    "This batch already has students. Remove or move them first."
            );
        }

        Long courseId = slot.getCourse().getId();
        YearMonth month = YearMonth.from(slot.getStartDate());
        slotRepository.delete(slot);
        renumberBatchNamesForMonth(courseId, month);
        return success(200, "Batch deleted", null);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getUnassignedStudents(Long courseId) {
        List<CourseBatchResponses.Student> students = enrollRepository
                .findPaidWithoutBatch(courseId, PaymentStatus.SUCCESS, CLOSED_STATUSES)
                .stream()
                .map(this::toStudentResponse)
                .toList();
        return success(200, "Paid students without a batch", students);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> searchAssignableStudents(Long courseId, String query) {
        String q = query == null ? "" : query.trim();
        if (q.length() < 2) {
            return success(200, "Type at least 2 characters", List.of());
        }

        List<CourseBatchResponses.Student> students = enrollRepository
                .searchAssignable(courseId, q, CLOSED_STATUSES, PageRequest.of(0, SEARCH_LIMIT))
                .stream()
                .map(this::toStudentResponse)
                .toList();
        return success(200, "Students", students);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> assignStudent(Long batchId, CourseBatchRequests.AssignStudent request) {
        CourseEnrollment enrollment = enrollRepository.findByIdForUpdate(request.getEnrollmentDbId()).orElse(null);
        if (enrollment == null) {
            return error(404, "Student enrollment not found");
        }

        if (isClosed(enrollment.getStatus())) {
            return error(400, "A rejected or dropped student cannot be added to a batch");
        }

        CourseBatchSlot current = enrollment.getBatchSlot();
        if (current != null && current.getId().equals(batchId)) {
            return error(400, "Student is already in this batch");
        }

        SeatResult seat = moveToSlot(enrollment, batchId);
        if (!seat.ok) {
            return error(seat.status, seat.message);
        }

        enrollment.setSlotReservedAt(null);
        enrollment.setStatus(EnrollmentStatus.ENROLLED);
        enrollRepository.save(enrollment);
        courseService.createStudentFromCourseEnrollment(enrollment);

        return success(200, "Student added to batch", toResponse(seat.slot, today(), nameFor(seat.slot)));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> removeStudent(Long batchId, CourseBatchRequests.AssignStudent request) {
        CourseEnrollment enrollment = enrollRepository.findByIdForUpdate(request.getEnrollmentDbId()).orElse(null);
        if (enrollment == null) {
            return error(404, "Student enrollment not found");
        }

        CourseBatchSlot current = enrollment.getBatchSlot();
        if (current == null || !current.getId().equals(batchId)) {
            return error(400, "Student is not in this batch");
        }

        if (current.getStartDate().isBefore(today())) {
            return error(400, "Students cannot be removed from a completed batch");
        }

        releaseSeat(enrollment);

        enrollment.setStatus(enrollment.getPaymentStatus() == PaymentStatus.SUCCESS
                ? EnrollmentStatus.PAYMENT_APPROVED
                : EnrollmentStatus.PAYMENT_PENDING);
        enrollRepository.save(enrollment);

        return success(200, "Student removed from batch", null);
    }

    // =====================================================================
    // Mobile app: enroll -> choose batch -> pay
    // =====================================================================

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getAvailableSlots(Long courseId) {
        if (!courseRepository.existsById(courseId)) {
            return error(404, "Course not found");
        }

        List<CourseBatchSlot> slots = slotRepository
                .findByCourse_IdAndStartDateGreaterThanEqualAndStatusOrderByStartDateAsc(
                        courseId, today(), SlotStatus.AVAILABLE);
        Map<Long, String> names = namesFor(slots);

        List<CourseBatchResponses.Batch> response = slots.stream()
                .map(slot -> toResponse(slot, today(), names.get(slot.getId())))
                .toList();
        return success(200, "Available course batches", response);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> reserveSlot(String enrollmentId, Long slotId) {
        if (slotId == null) {
            return error(400, "Batch is required");
        }

        CourseEnrollment enrollment = enrollRepository.findByEnrollmentIdForUpdate(enrollmentId).orElse(null);
        if (enrollment == null) {
            return error(404, "Course enrollment not found");
        }
        if (!canAccess(enrollment)) {
            return error(403, "This enrollment does not belong to you");
        }
        if (isClosed(enrollment.getStatus())) {
            return error(400, "This enrollment is closed");
        }

        boolean paid = enrollment.getPaymentStatus() == PaymentStatus.SUCCESS;
        CourseBatchSlot current = enrollment.getBatchSlot();

        if (current != null && enrollment.getSlotReservedAt() == null) {
            return error(400, "Batch is already selected");
        }

        if (current != null && current.getId().equals(slotId)) {
            enrollment.setSlotReservedAt(nowIst());
            enrollRepository.save(enrollment);
            return success(200, "Batch reserved. Complete payment to confirm.",
                    reserveResponse(enrollment, slotId, true));
        }

        SeatResult seat = moveToSlot(enrollment, slotId);
        if (!seat.ok) {
            return error(seat.status, seat.message);
        }

        if (paid) {
            enrollment.setStatus(EnrollmentStatus.ENROLLED);
            enrollment.setSlotReservedAt(null);
        } else {
            enrollment.setStatus(EnrollmentStatus.PAYMENT_PENDING);
            enrollment.setSlotReservedAt(nowIst());
        }
        enrollRepository.save(enrollment);

        if (paid) {
            onEnrollmentConfirmed(enrollment);
        }

        String message = paid
                ? "Batch selected successfully"
                : "Batch reserved. Complete payment to confirm.";
        return success(200, message, reserveResponse(enrollment, slotId, !paid));
    }

    @Transactional
    @Override
    public ApiResponseDto<?> createPaymentOrder(String enrollmentId) {
        return createOrderInternal(enrollmentId, null);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> createPaymentOrder(String enrollmentId, String couponCode) {
        return createOrderInternal(enrollmentId, couponCode);
    }

    private ApiResponseDto<?> createOrderInternal(String enrollmentId, String couponCode) {
        CourseEnrollment enrollment = enrollRepository.findByEnrollmentIdForUpdate(enrollmentId).orElse(null);
        if (enrollment == null) {
            return error(404, "Course enrollment not found");
        }
        if (!canAccess(enrollment)) {
            return error(403, "This enrollment does not belong to you");
        }
        if (enrollment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            return error(400, "Payment is already completed");
        }
        if (isClosed(enrollment.getStatus())) {
            return error(400, "This enrollment is closed");
        }
        if (enrollment.getBatchSlot() == null) {
            return error(400, "Please select a batch before payment");
        }

        BigDecimal price = enrollment.getCourse().getCoursePrice();
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            return error(400, "Course price is not configured");
        }
        if (razorpayKeyId == null || razorpayKeyId.isBlank()
                || razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            log.error("Razorpay keys are not configured");
            return error(500, "Payment configuration error");
        }

        BigDecimal payablePrice = price;
        String normalizedCoupon = (couponCode != null && !couponCode.isBlank())
                ? couponCode.trim()
                : null;

        com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.Quote promo = null;
        if (normalizedCoupon != null && promoCoupons.usesPromo(enrollment.getUserId(), normalizedCoupon,
                com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.COURSE)) {
            // A coupon code staff added in the dashboard
            try {
                promo = promoCoupons.quote(enrollment.getUserId(), normalizedCoupon,
                        com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.COURSE, price);
                payablePrice = promo.finalAmount();
            } catch (org.springframework.web.server.ResponseStatusException ex) {
                return error(ex.getStatusCode().value(), ex.getReason() != null ? ex.getReason() : "Invalid coupon");
            }
        } else if (normalizedCoupon != null && enrollment.getUserId() != null) {
            try {
                var couponInfo = scoreCouponService.validate(enrollment.getUserId(), normalizedCoupon);
                int discountPercent = couponInfo.discountPercent();
                BigDecimal discountAmount = price
                        .multiply(BigDecimal.valueOf(discountPercent))
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                payablePrice = price.subtract(discountAmount).max(BigDecimal.ZERO);
            } catch (org.springframework.web.server.ResponseStatusException ex) {
                int code = ex.getStatusCode().value();
                return error(code, ex.getReason() != null ? ex.getReason() : "Invalid coupon");
            }
        }

        try {
            long amountInPaise = payablePrice
                    .setScale(2, RoundingMode.HALF_UP)
                    .movePointRight(2)
                    .longValueExact();

            JSONObject options = new JSONObject();
            options.put("amount", amountInPaise);
            options.put("currency", "INR");
            options.put("receipt", enrollmentId);
            Order order = razorpayClient.orders.create(options);
            String orderId = order.get("id");

            enrollment.setRazorpayOrderId(orderId);
            if (promo != null) {
                promoCoupons.reserve(promo, enrollment.getUserId(), enrollmentId, orderId);
            }
            enrollment.setPaymentStatus(PaymentStatus.PENDING);
            if (enrollment.getStatus() != EnrollmentStatus.ENROLLED) {
                enrollment.setStatus(EnrollmentStatus.PAYMENT_PENDING);
            }

            if (enrollment.getSlotReservedAt() != null) {
                enrollment.setSlotReservedAt(nowIst());
            }
            enrollRepository.save(enrollment);

            CourseBatchResponses.PaymentOrder response = CourseBatchResponses.PaymentOrder.builder()
                    .enrollmentId(enrollmentId)
                    .razorpayOrderId(orderId)
                    .keyId(razorpayKeyId)
                    .amount(amountInPaise)
                    .currency("INR")
                    .paymentStatus(PaymentStatus.PENDING.name())
                    .enrollmentStatus(enrollment.getStatus().name())
                    .build();
            return success(200, "Razorpay order created", response);
        } catch (Exception e) {
            log.error("Razorpay order creation failed for {}", enrollmentId, e);
            return error(500, "Unable to create payment order");
        }
    }

    @Override
    @Transactional
    public ApiResponseDto<?> verifyPayment(CourseBatchRequests.VerifyPayment request) {
        CourseEnrollment enrollment = enrollRepository.findByEnrollmentIdForUpdate(request.getEnrollmentId()).orElse(null);
        if (enrollment == null) {
            return error(404, "Course enrollment not found");
        }
        if (!canAccess(enrollment)) {
            return error(403, "This enrollment does not belong to you");
        }

        if (enrollment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            return success(200, "Payment already verified", verifiedResponse(enrollment));
        }

        if (enrollment.getRazorpayOrderId() == null) {
            return error(400, "Razorpay order not found");
        }
        if (!enrollment.getRazorpayOrderId().equals(request.getRazorpayOrderId())) {
            return error(400, "Invalid Razorpay order");
        }
        if (razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            log.error("Razorpay key secret is not configured");
            return error(500, "Payment configuration error");
        }

        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", request.getRazorpayOrderId());
            attributes.put("razorpay_payment_id", request.getRazorpayPaymentId());
            attributes.put("razorpay_signature", request.getRazorpaySignature());

            if (!Utils.verifyPaymentSignature(attributes, razorpayKeySecret)) {
                log.warn("Course payment verification failed for {}", enrollment.getEnrollmentId());
                return error(400, "Payment verification failed");
            }
        } catch (Exception e) {
            log.error("Course payment verification error for {}", enrollment.getEnrollmentId(), e);
            return error(500, "Unable to verify payment");
        }

        // A dashboard coupon on this order counts as used now
        boolean promoUsed = promoCoupons.markPaid(request.getRazorpayOrderId(), request.getRazorpayPaymentId(),
                enrollment.getEnrollmentId()).isPresent();
        String couponToConsume = request.getCouponCode();
        // no dashboard coupon was reserved on this order, so the code was the customer's test reward
        if (!promoUsed && couponToConsume != null && !couponToConsume.isBlank() && enrollment.getUserId() != null) {
            try {
                scoreCouponService.consume(enrollment.getUserId(), couponToConsume.trim());
            } catch (Exception ex) {
                log.warn("Coupon consume warning for {} ({}): {}", enrollment.getEnrollmentId(), couponToConsume, ex.getMessage());
            }
        }

        enrollment.setPaymentId(request.getRazorpayPaymentId());
        enrollment.setPaymentReference(request.getRazorpayOrderId());
        enrollment.setRazorpaySignature(request.getRazorpaySignature());
        enrollment.setPaymentStatus(PaymentStatus.SUCCESS);

        boolean slotConfirmed = enrollment.getBatchSlot() != null;
        enrollment.setSlotReservedAt(null);
        enrollment.setStatus(slotConfirmed
                ? EnrollmentStatus.ENROLLED
                : EnrollmentStatus.PAYMENT_APPROVED);
        enrollRepository.save(enrollment);

        courseRepository.incrementEnrolledCount(enrollment.getCourse().getId());

        if (slotConfirmed) {
            onEnrollmentConfirmed(enrollment);
        }

        return success(
                200,
                slotConfirmed
                        ? "Payment verified successfully. Your batch is confirmed."
                        : "Payment verified successfully. Please select your batch.",
                verifiedResponse(enrollment)
        );
    }

    // =====================================================================
    // Seat hold clean-up
    // =====================================================================

    @Override
    @Transactional(readOnly = true)
    public List<Long> findExpiredHoldIds() {
        return enrollRepository.findExpiredHoldIds(PaymentStatus.SUCCESS, holdCutoff());
    }

    @Override
    @Transactional
    public boolean releaseExpiredHold(Long enrollmentDbId) {
        CourseEnrollment enrollment = enrollRepository.findByIdForUpdate(enrollmentDbId).orElse(null);
        if (enrollment == null || enrollment.getBatchSlot() == null) {
            return false;
        }

        if (enrollment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            return false;
        }
        LocalDateTime reservedAt = enrollment.getSlotReservedAt();
        if (reservedAt == null || !reservedAt.isBefore(holdCutoff())) {
            return false;
        }

        releaseSeat(enrollment);
        enrollRepository.save(enrollment);
        log.info("Course seat hold expired and released for {}", enrollment.getEnrollmentId());
        return true;
    }

    private static class SeatResult {
        final boolean ok;
        final int status;
        final String message;
        final CourseBatchSlot slot;

        private SeatResult(boolean ok, int status, String message, CourseBatchSlot slot) {
            this.ok = ok;
            this.status = status;
            this.message = message;
            this.slot = slot;
        }

        static SeatResult ok(CourseBatchSlot slot) {
            return new SeatResult(true, 200, null, slot);
        }

        static SeatResult fail(int status, String message) {
            return new SeatResult(false, status, message, null);
        }
    }

    private SeatResult moveToSlot(CourseEnrollment enrollment, Long targetId) {
        CourseBatchSlot current = enrollment.getBatchSlot();
        Long currentId = current != null ? current.getId() : null;

        CourseBatchSlot target;
        CourseBatchSlot old = null;

        if (currentId != null && currentId < targetId) {
            old = slotRepository.findSlotForUpdate(currentId).orElse(null);
            target = slotRepository.findSlotForUpdate(targetId).orElse(null);
        } else {
            target = slotRepository.findSlotForUpdate(targetId).orElse(null);
            if (currentId != null) {
                old = slotRepository.findSlotForUpdate(currentId).orElse(null);
            }
        }

        if (target == null) {
            return SeatResult.fail(404, "Batch not found");
        }

        if (!target.getCourse().getId().equals(enrollment.getCourse().getId())) {
            return SeatResult.fail(400, "This batch belongs to a different course");
        }

        if (target.getStartDate().isBefore(today())) {
            return SeatResult.fail(400, "This batch date has already passed");
        }

        if (target.getBookedStudents() >= target.getMaxStudents()) {
            refreshStatus(target);
            slotRepository.save(target);
            return SeatResult.fail(409, "This batch is already full");
        }

        if (old != null) {
            old.setBookedStudents(Math.max(0, old.getBookedStudents() - 1));
            refreshStatus(old);
            slotRepository.save(old);
        }

        target.setBookedStudents(target.getBookedStudents() + 1);
        refreshStatus(target);
        slotRepository.save(target);

        enrollment.setBatchSlot(target);
        return SeatResult.ok(target);
    }

    private void releaseSeat(CourseEnrollment enrollment) {
        CourseBatchSlot current = enrollment.getBatchSlot();
        if (current == null) {
            return;
        }

        CourseBatchSlot slot = slotRepository.findSlotForUpdate(current.getId()).orElse(null);
        if (slot != null) {
            slot.setBookedStudents(Math.max(0, slot.getBookedStudents() - 1));
            refreshStatus(slot);
            slotRepository.save(slot);
        }

        enrollment.setBatchSlot(null);
        enrollment.setSlotReservedAt(null);
    }

    private void refreshStatus(CourseBatchSlot slot) {
        slot.setStatus(slot.getBookedStudents() >= slot.getMaxStudents()
                ? SlotStatus.FULL
                : SlotStatus.AVAILABLE);
    }

    private void onEnrollmentConfirmed(CourseEnrollment enrollment) {
        try {
            courseService.createStudentFromCourseEnrollment(enrollment);
        } catch (Exception e) {
            log.error("Unable to create student for {}: {}", enrollment.getEnrollmentId(), e.getMessage());
        }

        try {
            emailService.sendEmail(
                    enrollment.getEmail(),
                    "Course Enrollment Confirmed — " + enrollment.getCourse().getCourseName(),
                    EmailTemplates.courseEnrolled(enrollment.getFullName(), enrollment.getCourse().getCourseName())
            );
        } catch (Exception e) {
            log.error("Failed to send course-enrolled email: {}", e.getMessage());
        }
    }

    private boolean canAccess(CourseEnrollment enrollment) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        boolean admin = auth.getAuthorities().stream()
                .anyMatch(a -> ADMIN_AUTHORITY.equals(a.getAuthority()));
        if (admin) {
            return true;
        }

        String email = auth.getName();
        if (email == null) {
            return false;
        }
        return userRepository.findByEmail(email)
                .map(user -> user.getId().equals(enrollment.getUserId()))
                .orElseGet(() -> email.equalsIgnoreCase(enrollment.getEmail()));
    }

    private LocalDate today() {
        return LocalDate.now(IST);
    }

    private LocalDateTime nowIst() {
        return LocalDateTime.now(IST);
    }

    private LocalDateTime holdCutoff() {
        return nowIst().minusMinutes(holdMinutes);
    }

    private Map<Long, String> namesFor(Collection<CourseBatchSlot> slots) {
        Map<Long, String> names = new HashMap<>();
        Set<String> done = new HashSet<>();

        for (CourseBatchSlot slot : slots) {
            Long courseId = slot.getCourse().getId();
            YearMonth month = YearMonth.from(slot.getStartDate());
            if (!done.add(courseId + ":" + month)) {
                continue;
            }

            List<CourseBatchSlot> inMonth = slotRepository
                    .findByCourse_IdAndStartDateBetweenOrderByStartDateAsc(
                            courseId, month.atDay(1), month.atEndOfMonth());

            String label = month.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            int number = 1;
            for (CourseBatchSlot s : inMonth) {
                names.put(s.getId(), label + " " + String.format("%02d", number));
                number++;
            }
        }
        return names;
    }

    private String nameFor(CourseBatchSlot slot) {
        String name = namesFor(List.of(slot)).get(slot.getId());
        if (name != null) {
            return name;
        }
        return YearMonth.from(slot.getStartDate()).getMonth()
                .getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                + " " + String.format("%02d", slot.getStartDate().getDayOfMonth());
    }

    private CourseBatchResponses.SlotReserved reserveResponse(CourseEnrollment enrollment, Long slotId, boolean paymentRequired) {
        LocalDateTime reservedAt = enrollment.getSlotReservedAt();
        return CourseBatchResponses.SlotReserved.builder()
                .enrollmentId(enrollment.getEnrollmentId())
                .slotId(slotId)
                .paymentRequired(paymentRequired)
                .holdMinutes((int) holdMinutes)
                .holdExpiresAt(reservedAt != null ? reservedAt.plusMinutes(holdMinutes) : null)
                .build();
    }

    private CourseBatchResponses.PaymentVerified verifiedResponse(CourseEnrollment enrollment) {
        return CourseBatchResponses.PaymentVerified.builder()
                .enrollmentId(enrollment.getEnrollmentId())
                .slotConfirmed(enrollment.getBatchSlot() != null)
                .enrollmentStatus(enrollment.getStatus() != null ? enrollment.getStatus().name() : null)
                .build();
    }

    private CourseBatchResponses.Batch toResponse(CourseBatchSlot slot, LocalDate today, String batchName) {
        return CourseBatchResponses.Batch.builder()
                .id(slot.getId())
                .courseId(slot.getCourse().getId())
                .courseName(slot.getCourse().getCourseName())
                .batchName(batchName)
                .startDate(slot.getStartDate())
                .batchDay(slot.getStartDate().getDayOfWeek().name())
                .maxStudents(slot.getMaxStudents())
                .bookedStudents(slot.getBookedStudents())
                .availableSeats(Math.max(0, slot.getMaxStudents() - slot.getBookedStudents()))
                .status(slot.getStatus().name())
                .past(slot.getStartDate().isBefore(today))
                .build();
    }

    private CourseBatchResponses.Student toStudentResponse(CourseEnrollment e) {
        PaymentStatus payment = e.getPaymentStatus() != null ? e.getPaymentStatus() : PaymentStatus.PENDING;
        boolean onHold = e.getBatchSlot() != null
                && e.getSlotReservedAt() != null
                && payment != PaymentStatus.SUCCESS;

        return CourseBatchResponses.Student.builder()
                .enrollmentDbId(e.getId())
                .enrollmentId(e.getEnrollmentId())
                .fullName(e.getFullName())
                .email(e.getEmail())
                .mobile(e.getMobile())
                .paymentStatus(payment.name())
                .enrollmentStatus(e.getStatus() != null ? e.getStatus().name() : null)
                .onHold(onHold)
                .build();
    }

    private ApiResponseDto<?> success(int status, String message, Object data) {
        return ApiResponseDto.builder()
                .statusCode(status)
                .success(true)
                .message(message)
                .data(data)
                .build();
    }

    private ApiResponseDto<?> error(int status, String message) {
        return ApiResponseDto.builder()
                .statusCode(status)
                .success(false)
                .message(message)
                .data(null)
                .build();
    }
}