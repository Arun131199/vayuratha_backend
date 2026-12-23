package com.vayurathaEcom.vayuecom.enitity.pilot;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** A day the pilot does not work: no jobs are offered for it. */
@Entity
@Table(name = "pilot_days_off", schema = "ecom",
        uniqueConstraints = @UniqueConstraint(columnNames = {"pilot_id", "day_off"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotDayOff {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pilot_id", nullable = false)
    private Long pilotId;

    @Column(name = "day_off", nullable = false)
    private LocalDate day;
}
