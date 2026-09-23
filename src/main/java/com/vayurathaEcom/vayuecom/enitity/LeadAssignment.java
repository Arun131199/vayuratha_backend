package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.enums.LeadType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "lead_assignments", schema = "ecom",
        uniqueConstraints = @UniqueConstraint(columnNames = {"lead_type", "entity_id"}))
public class LeadAssignment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "lead_type", nullable = false)
    private LeadType leadType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assigned_to", nullable = false)
    private CompanyUser assignedTo;

    @Column(name = "assigned_at", nullable = false)
    private LocalDateTime assignedAt;
}