package com.vayurathaEcom.vayuecom.enitity.jobs;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Admin-managed group of job posts (Internship, Job, ...), shown as a tile on the app's Jobs page. */
@Entity
@Table(name = "job_categories", schema = "ecom")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class JobCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Column(length = 300)
    private String description;

    /** Ionicons name used by the customer app, e.g. "school-outline". */
    @Column(length = 60)
    private String icon;

    @Column(name = "display_order")
    private Integer displayOrder;

    /** false = the category and its jobs are hidden in the customer app. */
    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.active == null) this.active = true;
    }
}
