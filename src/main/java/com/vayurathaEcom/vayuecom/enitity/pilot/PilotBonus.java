package com.vayurathaEcom.vayuecom.enitity.pilot;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** A bonus a pilot earned. One per week and target, so it can never be given twice. Paid with the weekly payout. */
@Entity
@Table(name = "pilot_bonuses", schema = "ecom",
        uniqueConstraints = @UniqueConstraint(columnNames = {"pilot_id", "week_start", "jobs"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotBonus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pilot_id", nullable = false)
    private Long pilotId;

    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @Column(nullable = false)
    private Integer jobs;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "earned_at", nullable = false)
    private LocalDateTime earnedAt;

    /** Empty until it is part of a payout. */
    @Column(name = "payout_id")
    private Long payoutId;
}
