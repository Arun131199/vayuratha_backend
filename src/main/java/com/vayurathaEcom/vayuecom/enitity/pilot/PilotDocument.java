package com.vayurathaEcom.vayuecom.enitity.pilot;

import com.vayurathaEcom.vayuecom.enums.pilots.PilotDocumentType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "pilot_documents",schema = "ecom",
        uniqueConstraints = @UniqueConstraint(columnNames = {"pilot_id", "type"}))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pilot_id", nullable = false)
    private Long pilotId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PilotDocumentType type;

    @Column(nullable = false, length = 1000)
    private String storageKey;

    @Column(length = 100)
    private String contentType;

    @Column(length = 255)
    private String originalName;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime uploadedAt;
}
