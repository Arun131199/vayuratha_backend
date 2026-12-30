package com.vayurathaEcom.vayuecom.enitity.meta;

import com.vayurathaEcom.vayuecom.enums.LeadType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A kind of lead that is shared automatically, and from when. Older leads are never touched. */
@Entity
@Table(name = "lead_share_rules", schema = "ecom")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeadShareRule {
    @Id
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(30)")
    private LeadType type;
    @Column(nullable = false)
    private LocalDateTime since;
}
