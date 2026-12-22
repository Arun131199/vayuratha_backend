package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Builder
@AllArgsConstructor
@Data
@NoArgsConstructor
public class MobileTest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private Integer questionCount;

    private Instant startTime;   // NEW - e.g. 11:00 AM today
    private Instant endTime;

    @Column(nullable = false)
    private Integer durationMinutes;

    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExamStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isDefaultForNewUsers=true;

    @Builder.Default
    @Column(nullable = false)
    private Boolean isArchived = false;

    /** Used as step 2 of job applications: free, never shown as the paid test. null = false (older tests) */
    @Builder.Default
    @Column(name = "job_test")
    private Boolean jobTest = false;

    public enum ExamStatus {
        DRAFT, LIVE, CLOSED
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (status == null) status = ExamStatus.DRAFT;
    }
}
