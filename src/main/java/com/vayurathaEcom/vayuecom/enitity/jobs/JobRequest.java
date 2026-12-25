package com.vayurathaEcom.vayuecom.enitity.jobs;

import com.vayurathaEcom.vayuecom.enums.jobs.JobRequestStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A customer asks for a job that is not in the open positions. */
@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "job_request", schema = "ecom")
public class JobRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "job_wanted", nullable = false, length = 150)
    private String jobWanted;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(nullable = false, length = 30)
    private String mobile;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "resume_original_name", nullable = false, length = 255)
    private String resumeOriginalName;

    @Column(name = "resume_object_name", nullable = false, length = 500)
    private String resumeObjectName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private JobRequestStatus status = JobRequestStatus.NEW;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
