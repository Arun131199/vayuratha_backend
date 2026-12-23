package com.vayurathaEcom.vayuecom.enitity.pilot;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** "Finish this many jobs in one week (Monday to Sunday) and get this much extra." */
@Entity
@Table(name = "pilot_bonus_rules", schema = "ecom")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotBonusRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Integer jobs;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;
}
