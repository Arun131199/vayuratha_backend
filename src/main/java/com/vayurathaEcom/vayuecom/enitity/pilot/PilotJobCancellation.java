package com.vayurathaEcom.vayuecom.enitity.pilot;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** A job the pilot accepted and then gave back. The booking itself stays open for other pilots. */
@Entity
@Table(name = "pilot_job_cancellations", schema = "ecom",
        indexes = {@Index(columnList = "pilot_id"), @Index(columnList = "enrollment_id")})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotJobCancellation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pilot_id", nullable = false)
    private Long pilotId;

    @Column(name = "enrollment_id", nullable = false)
    private Long enrollmentId;

    @Column(length = 40)
    private String bookingCode;

    private String serviceName;
    private String bookingDate;
    private String slotTime;

    @Column(nullable = false, length = 500)
    private String reason;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
