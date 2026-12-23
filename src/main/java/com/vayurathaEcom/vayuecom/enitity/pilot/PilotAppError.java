package com.vayurathaEcom.vayuecom.enitity.pilot;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** The pilot app crashed or a screen failed on a pilot's phone. Kept for 90 days. */
@Entity
@Table(name = "pilot_app_errors", schema = "ecom", indexes = @Index(columnList = "created_at"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotAppError {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pilot_id", nullable = false)
    private Long pilotId;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(length = 4000)
    private String stack;

    @Column(length = 200)
    private String screen;

    @Column(length = 40)
    private String appVersion;

    @Column(length = 120)
    private String device;

    private boolean fatal;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
