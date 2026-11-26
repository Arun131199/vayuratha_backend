package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "mobile_test_attempts",
        uniqueConstraints = @UniqueConstraint(columnNames = "payment_id"),
        indexes = {@Index(columnList = "user_id"), @Index(columnList = "test_id")})
@Getter
@Setter
@NoArgsConstructor
public class MobileTestAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    private MobileTest test;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private MobileTestPayment payment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttemptStatus status = AttemptStatus.IN_PROGRESS;

    @Column(nullable = false)
    private Instant startedAt;

    private Instant submittedAt;
    private Integer score;
    private Integer totalQuestions;
    private Double percentage;

    // comma separated ids of the questions served to this user
    @Column(columnDefinition = "TEXT")
    private String questionIds;

    private String couponCode;

    @ElementCollection
    @CollectionTable(name = "mobile_test_attempt_answer", joinColumns = @JoinColumn(name = "attempt_id"))
    @MapKeyColumn(name = "question_id")
    @Column(name = "selected_option", length = 1)
    private Map<Long, String> answers = new HashMap<>();

    public enum AttemptStatus {
        IN_PROGRESS, SUBMITTED, EXPIRED
    }
}