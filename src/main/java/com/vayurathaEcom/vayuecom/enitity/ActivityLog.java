package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** One change a staff member made in the dashboard. Written once, never edited. */
@Entity
@Table(name = "activity_log", schema = "ecom", indexes = {@Index(columnList = "created_at"), @Index(columnList = "staff_id")})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "staff_id")
    private Long staffId;

    @Column(name = "staff_name", length = 150)
    private String staffName;

    @Column(length = 60, nullable = false)
    private String module;

    @Column(length = 80, nullable = false)
    private String action;

    /** The order number, product name … that was changed */
    @Column(length = 200)
    private String target;

    /** "Status: PENDING → SHIPPED; Price: 100 → 120" */
    @Column(length = 2000)
    private String details;
}
