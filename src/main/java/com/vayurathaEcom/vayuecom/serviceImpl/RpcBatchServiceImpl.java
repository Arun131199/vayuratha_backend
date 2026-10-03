package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchAssignRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchCreateRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchGenerateRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchSeatsUpdateRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.RpcBatchDetailResponse;
import com.vayurathaEcom.vayuecom.DTO.response.RpcBatchGenerateResponse;
import com.vayurathaEcom.vayuecom.DTO.response.RpcBatchResponse;
import com.vayurathaEcom.vayuecom.DTO.response.RpcBatchStudentResponse;
import com.vayurathaEcom.vayuecom.DTO.response.RpcSlotReserveResponse;
import com.vayurathaEcom.vayuecom.enitity.RpcBatchSlot;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import com.vayurathaEcom.vayuecom.enums.BatchDay;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import com.vayurathaEcom.vayuecom.repository.RpcBatchSlotRepository;
import com.vayurathaEcom.vayuecom.repository.RpcRepository;
import com.vayurathaEcom.vayuecom.service.RpcBatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RpcBatchServiceImpl implements RpcBatchService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final long MAX_GENERATE_DAYS = 366;
    private static final int SEARCH_LIMIT = 20;

    private final RpcBatchSlotRepository slotRepository;
    private final RpcRepository rpcRepository;

    // How long a chosen-but-unpaid seat is held. Override in application.properties:
    //   rpc.slot-hold-minutes=15
    @Value("${rpc.slot-hold-minutes:15}")
    private long holdMinutes;

    // ====================================================================
    // Admin dashboard: batches
    // ====================================================================

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getAllBatches() {
        LocalDate today = today();
        List<RpcBatchResponse> batches = slotRepository.findAllByOrderByBatchDateAsc()
                .stream()
                .map(slot -> toResponse(slot, today))
                .toList();
        return success(200, "RPC batches", batches);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getBatchDetail(Long id) {
        RpcBatchSlot slot = slotRepository.findById(id).orElse(null);
        if (slot == null) {
            return error(404, "Batch not found");
        }

        List<RpcBatchStudentResponse> students = rpcRepository
                .findByBatchSlot_IdOrderByCreatedAtAsc(id)
                .stream()
                .map(this::toStudentResponse)
                .toList();

        RpcBatchDetailResponse detail = RpcBatchDetailResponse.builder()
                .batch(toResponse(slot, today()))
                .students(students)
                .build();
        return success(200, "RPC batch detail", detail);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> generateBatches(RpcBatchGenerateRequest request) {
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

        List<BatchDay> selectedDays = request.getDays();
        int created = 0;
        int skipped = 0;
        List<LocalDate> createdDates = new ArrayList<>();

        LocalDate date = start;
        while (!date.isAfter(end)) {
            BatchDay batchDay = toBatchDay(date.getDayOfWeek());

            if (batchDay != null && selectedDays.contains(batchDay)) {
                if (slotRepository.existsByBatchDateAndBatchDay(date, batchDay)) {
                    skipped++;
                } else {
                    slotRepository.save(RpcBatchSlot.builder()
                            .batchDate(date)
                            .batchDay(batchDay)
                            .maxStudents(request.getMaxStudents())
                            .bookedStudents(0)
                            .status(SlotStatus.AVAILABLE)
                            .build());
                    createdDates.add(date);
                    created++;
                }
            }
            date = date.plusDays(1);
        }

        RpcBatchGenerateResponse response = RpcBatchGenerateResponse.builder()
                .created(created)
                .skipped(skipped)
                .createdDates(createdDates)
                .build();

        String message = created == 0
                ? "No new batches created. All selected dates already exist."
                : created + " batch(es) created";
        return success(201, message, response);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> createBatch(RpcBatchCreateRequest request) {
        LocalDate date = request.getBatchDate();
        if (date.isBefore(today())) {
            return error(400, "Batch date cannot be in the past");
        }

        BatchDay batchDay = toBatchDay(date.getDayOfWeek());
        if (batchDay == null) {
            return error(400, "RPC batches can only be created on Monday or Thursday");
        }

        if (slotRepository.existsByBatchDateAndBatchDay(date, batchDay)) {
            return error(409, "A batch already exists on this date");
        }

        RpcBatchSlot slot = slotRepository.save(RpcBatchSlot.builder()
                .batchDate(date)
                .batchDay(batchDay)
                .maxStudents(request.getMaxStudents())
                .bookedStudents(0)
                .status(SlotStatus.AVAILABLE)
                .build());

        return success(201, "Batch created", toResponse(slot, today()));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateSeats(Long id, RpcBatchSeatsUpdateRequest request) {
        RpcBatchSlot slot = slotRepository.findSlotForUpdate(id).orElse(null);
        if (slot == null) {
            return error(404, "Batch not found");
        }

        if (slot.getBatchDate().isBefore(today())) {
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

        return success(200, "Seats updated", toResponse(slot, today()));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteBatch(Long id) {
        RpcBatchSlot slot = slotRepository.findSlotForUpdate(id).orElse(null);
        if (slot == null) {
            return error(404, "Batch not found");
        }

        boolean hasStudents = slot.getBookedStudents() > 0
                || !rpcRepository.findByBatchSlot_IdOrderByCreatedAtAsc(id).isEmpty();
        if (hasStudents) {
            return error(400, "This batch already has students. Remove or move them first.");
        }

        slotRepository.delete(slot);
        return success(200, "Batch deleted", null);
    }

    // ====================================================================
    // Admin dashboard: students inside a batch
    // ====================================================================

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getUnassignedStudents() {
        List<RpcBatchStudentResponse> students = rpcRepository
                .findByPaymentStatusAndBatchSlotIsNullOrderByCreatedAtAsc(PaymentStatus.SUCCESS)
                .stream()
                .map(this::toStudentResponse)
                .toList();
        return success(200, "Paid students without a batch", students);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> searchAssignableStudents(String query) {
        String q = query == null ? "" : query.trim();
        if (q.length() < 2) {
            return success(200, "Type at least 2 characters", List.of());
        }

        List<RpcBatchStudentResponse> students = rpcRepository
                .searchAssignable(
                        q,
                        List.of(EnrollmentStatus.REJECTED, EnrollmentStatus.DROPPED),
                        PageRequest.of(0, SEARCH_LIMIT))
                .stream()
                .map(this::toStudentResponse)
                .toList();
        return success(200, "Students", students);
    }

    // Admin adds a student to a batch (or moves a student from another batch).
    // The placement is permanent: it is never auto-released like a payment hold.
    @Override
    @Transactional
    public ApiResponseDto<?> assignStudent(Long batchId, RpcBatchAssignRequest request) {
        RpcEnroll enrollment = rpcRepository.findByIdForUpdate(request.getRpcEnrollId()).orElse(null);
        if (enrollment == null) {
            return error(404, "Student enrollment not found");
        }

        if (enrollment.getStatus() == EnrollmentStatus.REJECTED
                || enrollment.getStatus() == EnrollmentStatus.DROPPED) {
            return error(400, "A rejected or dropped student cannot be added to a batch");
        }

        RpcBatchSlot current = enrollment.getBatchSlot();
        if (current != null && current.getId().equals(batchId)) {
            return error(400, "Student is already in this batch");
        }

        SeatResult seat = moveToSlot(enrollment, batchId);
        if (!seat.ok) {
            return error(seat.status, seat.message);
        }

        enrollment.setSlotReservedAt(null);
        enrollment.setStatus(EnrollmentStatus.ENROLLED);
        rpcRepository.save(enrollment);

        return success(200, "Student added to batch", toResponse(seat.slot, today()));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> removeStudent(Long batchId, RpcBatchAssignRequest request) {
        RpcEnroll enrollment = rpcRepository.findByIdForUpdate(request.getRpcEnrollId()).orElse(null);
        if (enrollment == null) {
            return error(404, "Student enrollment not found");
        }

        RpcBatchSlot current = enrollment.getBatchSlot();
        if (current == null || !current.getId().equals(batchId)) {
            return error(400, "Student is not in this batch");
        }

        if (current.getBatchDate().isBefore(today())) {
            return error(400, "Students cannot be removed from a completed batch");
        }

        releaseSeat(enrollment);

        // Paid students go back to "waiting for a batch", unpaid ones to "payment pending"
        enrollment.setStatus(enrollment.getPaymentStatus() == PaymentStatus.SUCCESS
                ? EnrollmentStatus.PAYMENT_APPROVED
                : EnrollmentStatus.PAYMENT_PENDING);
        rpcRepository.save(enrollment);

        return success(200, "Student removed from batch", null);
    }

    // ====================================================================
    // Mobile app: choose the batch first, pay afterwards
    // ====================================================================

    @Override
    @Transactional
    public ApiResponseDto<?> reserveSlotForStudent(String enrollmentId, Long slotId) {
        RpcEnroll enrollment = rpcRepository.findByEnrollmentIdForUpdate(enrollmentId).orElse(null);
        if (enrollment == null) {
            return error(404, "RPC enrollment not found");
        }

        boolean paid = enrollment.getPaymentStatus() == PaymentStatus.SUCCESS;
        RpcBatchSlot current = enrollment.getBatchSlot();

        if (paid && current != null) {
            return error(400, "Batch is already selected");
        }

        // Same batch again (e.g. "Pay now" after a cancelled payment): just extend the hold
        if (current != null && current.getId().equals(slotId)) {
            enrollment.setSlotReservedAt(nowIst());
            rpcRepository.save(enrollment);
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
        rpcRepository.save(enrollment);

        String message = paid
                ? "RPC batch selected successfully"
                : "Batch reserved. Complete payment to confirm.";
        return success(200, message, reserveResponse(enrollment, slotId, !paid));
    }

    // ====================================================================
    // Hold clean-up
    // ====================================================================

    @Override
    @Transactional(readOnly = true)
    public List<Long> findExpiredHoldIds() {
        return rpcRepository.findExpiredHoldIds(PaymentStatus.SUCCESS, holdCutoff());
    }

    // One enrollment per transaction, so the job never keeps many seat locks at once
    @Override
    @Transactional
    public boolean releaseExpiredHold(Long rpcEnrollId) {
        RpcEnroll enrollment = rpcRepository.findByIdForUpdate(rpcEnrollId).orElse(null);
        if (enrollment == null || enrollment.getBatchSlot() == null) {
            return false;
        }

        // Re-check under the lock: the student may have paid a moment ago
        if (enrollment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            return false;
        }
        LocalDateTime reservedAt = enrollment.getSlotReservedAt();
        if (reservedAt == null || !reservedAt.isBefore(holdCutoff())) {
            return false;
        }

        releaseSeat(enrollment);
        rpcRepository.save(enrollment);
        log.info("RPC seat hold expired and released for {}", enrollment.getEnrollmentId());
        return true;
    }

    // ====================================================================
    // Seat helpers (callers must already hold the enrollment row lock)
    // ====================================================================

    private static class SeatResult {
        final boolean ok;
        final int status;
        final String message;
        final RpcBatchSlot slot;

        private SeatResult(boolean ok, int status, String message, RpcBatchSlot slot) {
            this.ok = ok;
            this.status = status;
            this.message = message;
            this.slot = slot;
        }

        static SeatResult ok(RpcBatchSlot slot) {
            return new SeatResult(true, 200, null, slot);
        }

        static SeatResult fail(int status, String message) {
            return new SeatResult(false, status, message, null);
        }
    }

    // Takes one seat in the target batch and frees the seat in the previous batch (if any)
    private SeatResult moveToSlot(RpcEnroll enrollment, Long targetId) {
        RpcBatchSlot current = enrollment.getBatchSlot();
        Long currentId = current != null ? current.getId() : null;

        RpcBatchSlot target;
        RpcBatchSlot old = null;

        // Always lock in ascending id order so two moves can never deadlock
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
            return SeatResult.fail(404, "Batch slot not found");
        }

        if (target.getBatchDate().isBefore(today())) {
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

    private void releaseSeat(RpcEnroll enrollment) {
        RpcBatchSlot current = enrollment.getBatchSlot();
        if (current == null) {
            return;
        }

        RpcBatchSlot slot = slotRepository.findSlotForUpdate(current.getId()).orElse(null);
        if (slot != null) {
            slot.setBookedStudents(Math.max(0, slot.getBookedStudents() - 1));
            refreshStatus(slot);
            slotRepository.save(slot);
        }

        enrollment.setBatchSlot(null);
        enrollment.setSlotReservedAt(null);
    }

    // ====================================================================
    // Misc helpers
    // ====================================================================

    private LocalDate today() {
        return LocalDate.now(IST);
    }

    private LocalDateTime nowIst() {
        return LocalDateTime.now(IST);
    }

    private LocalDateTime holdCutoff() {
        return nowIst().minusMinutes(holdMinutes);
    }

    private BatchDay toBatchDay(DayOfWeek day) {
        return switch (day) {
            case MONDAY -> BatchDay.MONDAY;
            case THURSDAY -> BatchDay.THURSDAY;
            default -> null;
        };
    }

    private void refreshStatus(RpcBatchSlot slot) {
        slot.setStatus(slot.getBookedStudents() >= slot.getMaxStudents()
                ? SlotStatus.FULL
                : SlotStatus.AVAILABLE);
    }

    private RpcSlotReserveResponse reserveResponse(RpcEnroll enrollment, Long slotId, boolean paymentRequired) {
        LocalDateTime reservedAt = enrollment.getSlotReservedAt();
        return RpcSlotReserveResponse.builder()
                .enrollmentId(enrollment.getEnrollmentId())
                .slotId(slotId)
                .paymentRequired(paymentRequired)
                .holdMinutes((int) holdMinutes)
                .holdExpiresAt(reservedAt != null ? reservedAt.plusMinutes(holdMinutes) : null)
                .build();
    }

    private RpcBatchResponse toResponse(RpcBatchSlot slot, LocalDate today) {
        return RpcBatchResponse.builder()
                .id(slot.getId())
                .batchDate(slot.getBatchDate())
                .batchDay(slot.getBatchDay().name())
                .maxStudents(slot.getMaxStudents())
                .bookedStudents(slot.getBookedStudents())
                .availableSeats(Math.max(0, slot.getMaxStudents() - slot.getBookedStudents()))
                .status(slot.getStatus().name())
                .past(slot.getBatchDate().isBefore(today))
                .build();
    }

    private RpcBatchStudentResponse toStudentResponse(RpcEnroll e) {
        PaymentStatus payment = e.getPaymentStatus() != null ? e.getPaymentStatus() : PaymentStatus.PENDING;
        boolean onHold = e.getBatchSlot() != null
                && e.getSlotReservedAt() != null
                && payment != PaymentStatus.SUCCESS;

        return RpcBatchStudentResponse.builder()
                .rpcEnrollId(e.getId())
                .enrollmentId(e.getEnrollmentId())
                .username(e.getUsername())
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