package com.vayurathaEcom.vayuecom.enitity.jobs;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** A candidate's one try at the test linked to the job they applied for (no payment, no coupon). */
@Entity
@Table(name = "job_test_attempts", uniqueConstraints = @UniqueConstraint(columnNames = "application_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobTestAttempt {

    public enum Status { IN_PROGRESS, SUBMITTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "test_id", nullable = false)
    private Long testId;

    /** The questions served, in order: "12,7,31" */
    @Column(name = "question_ids", columnDefinition = "TEXT", nullable = false)
    private String questionIds;

    /** Answers given: "12:A,7:C" */
    @Column(columnDefinition = "TEXT")
    private String answers;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    @Builder.Default
    private Status status = Status.IN_PROGRESS;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    private Integer score;

    @Column(name = "total_questions")
    private Integer totalQuestions;

    private Double percentage;
}
