package com.vayurathaEcom.vayuecom.enitity.pilot;

import com.vayurathaEcom.vayuecom.enums.pilots.ReviewerRole;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "job_reviews",schema = "ecom",
        uniqueConstraints = @UniqueConstraint(columnNames = {"enrollment_id", "reviewer"}),
        indexes = {@Index(columnList = "pilot_id"), @Index(columnList = "customer_email")})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_id", nullable = false)
    private Long enrollmentId;

    @Column(name = "pilot_id", nullable = false)
    private Long pilotId;

    @Column(name = "customer_email", nullable = false)
    private String customerEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReviewerRole reviewer;

    /** 1 - 5 */
    @Column(nullable = false)
    private Integer rating;

    /** Select panna options, "|" la separate panni. eg. "On time|Even spray coverage" */
    @Column(length = 1000)
    private String tags;

    @Column(length = 1000)
    private String comment;

    private String serviceName;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
