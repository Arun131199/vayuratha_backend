package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class CourseBatchResponses {

    private CourseBatchResponses() {
    }

    /** A course the customer can add to the booking they are making, with its open batches. */
    public record AddOnCourse(Long id, String courseName, String courseImage, java.math.BigDecimal price,
                              String duration, java.math.BigDecimal initialAmount, List<Batch> slots) {
    }

    // Used by the admin dashboard AND the mobile app slot list
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Batch {
        private Long id;
        private Long courseId;
        private String courseName;
        private String batchName;
        private LocalDate startDate;
        private String batchDay;
        private Integer maxStudents;
        private Integer bookedStudents;
        private Integer availableSeats;
        private String status;
        private boolean past;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Student {
        private Long enrollmentDbId;
        private String enrollmentId;
        private String fullName;
        private String email;
        private String mobile;
        private String paymentStatus;
        private String enrollmentStatus;
        private boolean onHold;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BatchDetail {
        private Batch batch;
        private List<Student> students;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Generated {
        private int created;
        private int skipped;
        private List<LocalDate> createdDates;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SlotReserved {
        private String enrollmentId;
        private Long slotId;
        // true  -> user still has to pay
        // false -> user had already paid, the batch is confirmed now
        private boolean paymentRequired;
        private int holdMinutes;
        private LocalDateTime holdExpiresAt;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PaymentOrder {
        private String enrollmentId;
        private String razorpayOrderId;
        private String keyId;
        // in paise
        private Long amount;
        private String currency;
        private String paymentStatus;
        private String enrollmentStatus;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PaymentVerified {
        private String enrollmentId;
        // false -> payment is done but the held seat had already expired,
        //          the user has to choose a batch again
        private boolean slotConfirmed;
        // null -> no add-on course; false -> paid, but its seat expired: choose its batch again
        private Boolean addOnSlotConfirmed;
        // still to pay, both courses together
        private java.math.BigDecimal balance;
        private String enrollmentStatus;
    }
}