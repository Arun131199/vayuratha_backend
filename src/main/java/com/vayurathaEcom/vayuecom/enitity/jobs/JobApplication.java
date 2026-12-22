package com.vayurathaEcom.vayuecom.enitity.jobs;

import com.vayurathaEcom.vayuecom.enums.jobs.ApplicationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(
        name = "job_application",
        schema = "ecom",
        uniqueConstraints = @UniqueConstraint(columnNames = {"job_id","user_id"})
)
public class JobApplication {
    public enum Gender {
        MALE, FEMALE, OTHER, PREFER_NOT_TO_SAY
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 150)
    private String applicantName;

    @Column(nullable = false, length = 150)
    private String applicantEmail;

    @Column(nullable = false, length = 30)
    private String applicantMobile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Gender applicantGender;

    @Column(length = 255)
    private String portfolioUrl;

    @Column(columnDefinition = "TEXT")
    private String coverNote;

    @Column(nullable = false, length = 255)
    private String resumeOriginalName;

    // GCS object key inside the bucket, e.g. resumes/job_1/user_2/uuid.pdf
    @Column(nullable = false, length = 500)
    private String resumeObjectName;

    @Column(nullable = false)
    private Long resumeSizeBytes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    @Builder.Default
    private ApplicationStatus status = ApplicationStatus.APPLIED;

    @Column(nullable = false, updatable = false)
    private LocalDateTime appliedAt;

    @Column(length = 60)
    private String interviewTime;

    @Column(length = 40)
    private String interviewMode;  //ONLINE|MOBILE|IN_PERSON

    @Column(length = 300)
    private String interviewDetails;

    private LocalDate interviewDate;

    private LocalDateTime interviewerMailSendAt;

    // ---- Hiring steps: online interview -> test in the app -> in-person interview (null = pending) ----
    @Enumerated(EnumType.STRING)
    @Column(name = "online_interview_result", length = 10)
    private com.vayurathaEcom.vayuecom.enums.jobs.StageResult onlineInterviewResult;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_result", length = 10)
    private com.vayurathaEcom.vayuecom.enums.jobs.StageResult testResult;

    @Enumerated(EnumType.STRING)
    @Column(name = "in_person_result", length = 10)
    private com.vayurathaEcom.vayuecom.enums.jobs.StageResult inPersonResult;

    @Column(name = "stage_updated_at")
    private LocalDateTime stageUpdatedAt;

    /** when the "you are selected" mail was last sent from the dashboard */
    @Column(name = "selection_mail_sent_at")
    private LocalDateTime selectionMailSentAt;

    @PrePersist
    protected void onCreate() {
        this.appliedAt = LocalDateTime.now();
        if (this.status == null) this.status = ApplicationStatus.APPLIED;
    }

}
