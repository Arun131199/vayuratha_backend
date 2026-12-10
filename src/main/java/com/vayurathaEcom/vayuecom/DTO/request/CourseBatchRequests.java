package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public final class CourseBatchRequests {

    private CourseBatchRequests() {
    }

    // Admin: one batch
    @Data
    public static class CreateBatch {
        @NotNull(message = "Course is required")
        private Long courseId;

        @NotNull(message = "Start date is required")
        private LocalDate startDate;

        @NotNull(message = "Seats per batch is required")
        @Min(value = 1, message = "Seats per batch must be at least 1")
        @Max(value = 100, message = "Seats per batch cannot exceed 100")
        private Integer maxStudents;
    }

    // Admin: many batches (date range + week days)
    @Data
    public static class GenerateBatches {
        @NotNull(message = "Course is required")
        private Long courseId;

        @NotNull(message = "Start date is required")
        private LocalDate startDate;

        @NotNull(message = "End date is required")
        private LocalDate endDate;

        @NotEmpty(message = "Select at least one day of the week")
        private List<DayOfWeek> days;

        @NotNull(message = "Seats per batch is required")
        @Min(value = 1, message = "Seats per batch must be at least 1")
        @Max(value = 100, message = "Seats per batch cannot exceed 100")
        private Integer maxStudents;
    }

    @Data
    public static class UpdateSeats {
        @NotNull(message = "Seats per batch is required")
        @Min(value = 1, message = "Seats per batch must be at least 1")
        @Max(value = 100, message = "Seats per batch cannot exceed 100")
        private Integer maxStudents;
    }

    // Admin: add / remove a student. enrollmentDbId = primary key (id) of the course_enrollments row
    @Data
    public static class AssignStudent {
        @NotNull(message = "Student is required")
        private Long enrollmentDbId;
    }

    // Mobile app: user picked a batch
    @Data
    public static class SelectSlot {
        @NotNull(message = "Batch is required")
        private Long slotId;
    }

    // Mobile app: Razorpay checkout finished
    @Data
    public static class VerifyPayment {
        @NotBlank(message = "Enrollment ID is required")
        private String enrollmentId;

        @NotBlank(message = "Razorpay order ID is required")
        private String razorpayOrderId;

        @NotBlank(message = "Razorpay payment ID is required")
        private String razorpayPaymentId;

        @NotBlank(message = "Razorpay signature is required")
        private String razorpaySignature;

        private String couponCode;
    }
}