package com.vayurathaEcom.vayuecom.enitity.jobs;

import com.vayurathaEcom.vayuecom.enums.jobs.EmploymentType;
import com.vayurathaEcom.vayuecom.enums.jobs.JobStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name="job_postings",schema = "ecom")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class JobPosting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false,length = 180)
    private String title;

    @Column(nullable = false,length = 180)
    private String department;

    @Column(nullable = false,length = 180)
    private String location;

    @Column(length = 180)
    @Builder.Default
    private String workMode="On-site";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false,length = 60)
    @Builder.Default
    private EmploymentType employmentType=EmploymentType.FULL_TIME;

    @Column(length = 80)
    private String experienceRequired;

    @Column(length = 120)
    private String salaryRange;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String requirements;

    private LocalDate applicationDeadline;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private JobStatus status = JobStatus.OPEN;

    private String postedBy;

    /** null = not categorised yet (jobs posted before categories existed). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    private JobCategory category;

    @Column(name = "archived")
    @Builder.Default
    private Boolean archived = false;

    /** The test candidates take in the app as step 2 (a test marked "job test"); null = none yet. */
    @Column(name = "job_test_id")
    private Long jobTestId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) this.status = JobStatus.OPEN;
        if (this.employmentType == null) this.employmentType = EmploymentType.FULL_TIME;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

}
