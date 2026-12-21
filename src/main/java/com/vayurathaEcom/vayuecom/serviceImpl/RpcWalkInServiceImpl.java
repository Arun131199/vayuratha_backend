package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.RpcMarkPaidRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcWalkInRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.RpcBatchSlot;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import com.vayurathaEcom.vayuecom.enitity.RpcPayment;
import com.vayurathaEcom.vayuecom.service.rpto.RptoService;
import java.math.BigDecimal;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import com.vayurathaEcom.vayuecom.repository.RpcBatchSlotRepository;
import com.vayurathaEcom.vayuecom.repository.RpcRepository;
import com.vayurathaEcom.vayuecom.service.RpcWalkInService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RpcWalkInServiceImpl implements RpcWalkInService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    // Columns that are NOT NULL in rpc_enrollment get this value when the admin leaves them blank
    private static final String NOT_PROVIDED = "-";

    // Used when no email is entered. Unique per student, valid for @Email, never delivered.
    private static final String PLACEHOLDER_EMAIL_DOMAIN = "noemail.invalid";

    private final RpcRepository rpcRepository;
    private final RpcBatchSlotRepository slotRepository;
    private final com.vayurathaEcom.vayuecom.repository.RpcPaymentRepository paymentRepository;

    @Override
    @Transactional
    public ApiResponseDto<?> addWalkInStudent(Long batchId, RpcWalkInRequest request) {
        PaymentStatus payment = request.getPaymentStatus();
        if (payment != PaymentStatus.SUCCESS && payment != PaymentStatus.PENDING) {
            return error(400, "Payment status must be Paid or Not paid");
        }

        String mobile = request.getMobile().replaceAll("[\\s-]", "");

        // Same person registered from the app already: use the existing registration instead
        boolean exists = rpcRepository.existsByMobileAndStatusNotIn(
                mobile,
                List.of(EnrollmentStatus.REJECTED, EnrollmentStatus.DROPPED)
        );
        if (exists) {
            return error(409, "A student with this mobile number is already registered. "
                    + "Use the \"Existing registration\" tab to add them.");
        }

        RpcBatchSlot slot = slotRepository.findSlotForUpdate(batchId).orElse(null);
        if (slot == null) {
            return error(404, "Batch not found");
        }

        if (slot.getBatchDate().isBefore(LocalDate.now(IST))) {
            return error(400, "This batch date has already passed");
        }

        if (slot.getBookedStudents() >= slot.getMaxStudents()) {
            return error(409, "This batch is already full");
        }

        boolean paid = payment == PaymentStatus.SUCCESS;
        BigDecimal fee = slot.getRpto() != null ? slot.getRpto().getFee() : RptoService.DEFAULT_FEE;
        BigDecimal collected = request.getAmountPaid() != null ? request.getAmountPaid() : fee;
        if (paid && !validAmount(collected, fee)) {
            return error(400, "Amount paid must be between ₹1 and the full fee of ₹" + fee.toBigInteger());
        }

        int booked = slot.getBookedStudents() + 1;
        slot.setBookedStudents(booked);
        slot.setStatus(booked >= slot.getMaxStudents() ? SlotStatus.FULL : SlotStatus.AVAILABLE);
        slotRepository.save(slot);

        String enrollmentId = nextEnrollmentId();

        RpcEnroll enrollment = RpcEnroll.builder()
                .enrollmentId(enrollmentId)
                .username(request.getUsername().trim())
                .mobile(mobile)
                .email(resolveEmail(request.getEmail(), enrollmentId))
                .age(valueOrDefault(request.getAge()))
                .gender(valueOrDefault(request.getGender()))
                .address(valueOrDefault(request.getAddress()))
                .city(valueOrDefault(request.getCity()))
                .state(valueOrDefault(request.getState()))
                .postalCode(valueOrDefault(request.getPostalCode()))
                .country("India")
                .paymentStatus(payment)
                .status(paid ? EnrollmentStatus.ENROLLED : EnrollmentStatus.PAYMENT_PENDING)
                .batchSlot(slot)
                .rpto(slot.getRpto())
                .totalFee(fee)
                .amountPaid(paid ? collected : null)
                .adminNotes(buildNote(paid, request.getPaymentNote()))
                .build();

        rpcRepository.save(enrollment);
        if (paid) recordOffline(enrollmentId, collected, request.getPaymentNote());
        log.info("Walk-in RPC student {} added to batch {}", enrollmentId, batchId);

        return success(201, "Student added to batch", enrollmentId);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> markPaid(Long batchId, RpcMarkPaidRequest request) {
        RpcEnroll enrollment = rpcRepository.findByIdForUpdate(request.getRpcEnrollId()).orElse(null);
        if (enrollment == null) {
            return error(404, "Student enrollment not found");
        }

        RpcBatchSlot current = enrollment.getBatchSlot();
        if (current == null || !current.getId().equals(batchId)) {
            return error(400, "Student is not in this batch");
        }

        boolean alreadyPaid = enrollment.getPaymentStatus() == PaymentStatus.SUCCESS;
        if (enrollment.getTotalFee() == null) {
            enrollment.setTotalFee(current.getRpto() != null ? current.getRpto().getFee() : RptoService.DEFAULT_FEE);
        }
        BigDecimal due = alreadyPaid ? enrollment.getBalance() : enrollment.getTotalFee();
        if (due.signum() <= 0) {
            return error(400, "Payment is already marked as paid");
        }
        BigDecimal amount = request.getAmount() != null ? request.getAmount() : due;
        if (!validAmount(amount, due)) {
            return error(400, "Amount must be between ₹1 and the ₹" + due.toBigInteger() + " still due");
        }
        BigDecimal before = alreadyPaid && enrollment.getAmountPaid() != null ? enrollment.getAmountPaid() : BigDecimal.ZERO;
        enrollment.setAmountPaid(before.add(amount));
        recordOffline(enrollment.getEnrollmentId(), amount, request.getPaymentNote());

        enrollment.setPaymentStatus(PaymentStatus.SUCCESS);
        // Collecting a balance must not change the status of a student who is already in, or done
        if (!alreadyPaid) enrollment.setStatus(EnrollmentStatus.ENROLLED);
        // The seat is now permanent, so the unpaid-hold clean-up must never touch it
        enrollment.setSlotReservedAt(null);

        String note = request.getPaymentNote() == null ? "" : request.getPaymentNote().trim();
        String entry = "₹" + amount.toPlainString() + " marked as paid by admin" + (note.isEmpty() ? "" : ": " + note);
        String existing = enrollment.getAdminNotes();
        enrollment.setAdminNotes(existing == null || existing.isBlank()
                ? entry
                : existing + "\n" + entry);

        rpcRepository.save(enrollment);
        return success(200, "Payment marked as paid", null);
    }

    // ---------- helpers ----------

    private static boolean validAmount(BigDecimal amount, BigDecimal max) {
        return amount.compareTo(BigDecimal.ONE) >= 0 && amount.compareTo(max) <= 0 && amount.stripTrailingZeros().scale() <= 2;
    }

    private void recordOffline(String enrollmentId, BigDecimal amount, String note) {
        paymentRepository.save(RpcPayment.builder()
                .enrollmentId(enrollmentId).type("OFFLINE").amount(amount).status(RpcPayment.PAID)
                .note(note == null || note.isBlank() ? null : note.trim())
                .paidAt(java.time.LocalDateTime.now(IST)).build());
    }

    // Same RPC001 style as the mobile enrollment, but never reuses an id that already exists
    private String nextEnrollmentId() {
        long next = rpcRepository.count() + 1;
        String id;
        do {
            id = String.format("RPC%03d", next);
            next++;
        } while (rpcRepository.findByEnrollmentId(id).isPresent());
        return id;
    }

    private String resolveEmail(String email, String enrollmentId) {
        if (email != null && !email.isBlank()) {
            return email.trim();
        }
        return enrollmentId.toLowerCase() + "@" + PLACEHOLDER_EMAIL_DOMAIN;
    }

    private String valueOrDefault(String value) {
        return value == null || value.isBlank() ? NOT_PROVIDED : value.trim();
    }

    private String buildNote(boolean paid, String paymentNote) {
        StringBuilder note = new StringBuilder("Walk-in student added by admin (")
                .append(paid ? "paid directly" : "payment pending")
                .append(")");
        if (paymentNote != null && !paymentNote.isBlank()) {
            note.append(": ").append(paymentNote.trim());
        }
        return note.toString();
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