package com.vayurathaEcom.vayuecom.enitity.pilot;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "pilot_payout_accounts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotPayoutAccount {

    public enum Method { BANK, UPI }

    public enum Status { PENDING_REVIEW, VERIFIED, REJECTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pilot_id", nullable = false, unique = true)
    private Long pilotId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Method method;

    @Column(name = "account_holder_name", length = 120)
    private String accountHolderName;

    @Column(name = "account_number", length = 20)
    private String accountNumber;

    @Column(length = 11)
    private String ifsc;

    @Column(name = "upi_id", length = 100)
    private String upiId;

    @Column(length = 10)
    private String pan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(length = 500)
    private String note;

    @Column(name = "rzp_contact_id", length = 40)
    private String rzpContactId;

    @Column(name = "rzp_fund_account_id", length = 40)
    private String rzpFundAccountId;

    private LocalDateTime submittedAt;
    private LocalDateTime verifiedAt;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}