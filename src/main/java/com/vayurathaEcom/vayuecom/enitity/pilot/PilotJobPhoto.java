package com.vayurathaEcom.vayuecom.enitity.pilot;

import com.vayurathaEcom.vayuecom.enums.pilots.JobPhotoStage;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** Work proof: a photo of the site before or after the job. The file is in the private Google Cloud bucket. */
@Entity
@Table(name = "pilot_job_photos", schema = "ecom", indexes = @Index(columnList = "enrollment_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotJobPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_id", nullable = false)
    private Long enrollmentId;

    @Column(name = "pilot_id", nullable = false)
    private Long pilotId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private JobPhotoStage stage;

    @Column(nullable = false, length = 300)
    private String storageKey;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
