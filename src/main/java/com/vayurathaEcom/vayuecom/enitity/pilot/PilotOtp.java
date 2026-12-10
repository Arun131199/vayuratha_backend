package com.vayurathaEcom.vayuecom.enitity.pilot;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotOtpPurpose;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotOtpPurpose;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "pilot_otps",schema = "ecom", indexes = @Index(columnList = "mobile"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PilotOtp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String mobile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PilotOtpPurpose purpose;

    @Column(nullable = false, length = 100)
    private String otpHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Builder.Default
    private Integer attempts = 0;

    @Builder.Default
    private Boolean used = false;

    /** REGISTER ku: OTP verify aana apram pilot create panna indha details. */
    @Column(length = 120)
    private String fullName;

    @Column(length = 100)
    private String city;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
