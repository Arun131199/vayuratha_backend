package com.vayurathaEcom.vayuecom.enitity.pilot;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pilot_payouts", indexes = {
        @Index(name = "idx_pilot_payouts_pilot", columnList = "pilot_id"),
        @Index(name = "idx_pilot_payouts_status", columnList = "status")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotPayout {
    public enum Status { PROCESSING, PAID, FAILED, REVERSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pilot_id", nullable = false)
    private Long pilotId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "job_count", nullable = false)
    private Integer jobCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private PilotPayoutAccount.Method method;

    @Column(length = 120)
    private String destination;

    @Column(name = "rzp_fund_account_id", length = 40)
    private String rzpFundAccountId;

    @Column(name = "rzp_payout_id", length = 40)
    private String rzpPayoutId;

    @Column(length = 60)
    private String utr;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "run_type", length = 20)
    private String runType;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime paidAt;
    private LocalDateTime updatedAt;
}