package com.vayurathaEcom.vayuecom.enitity.meta;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A staff member who gets new leads in turn. */
@Entity
@Table(name = "lead_share_members", schema = "ecom")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeadShareMember {
    @Id
    private Long staffId;
    @Column(nullable = false)
    private boolean paused;
    private LocalDateTime lastAssignedAt;
}
