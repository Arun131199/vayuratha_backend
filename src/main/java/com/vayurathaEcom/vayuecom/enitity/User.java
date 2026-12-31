package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.enums.AuthProvider;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Entity
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Table(name = "users",schema = "ecom")
@Builder
public class User{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long Id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false,unique = true)
    private String email;

    /** Empty for a Google login until the customer verifies a number. */
    @Column(unique = true)
    private String mobile;

    @Column(nullable = false)
    private String password;

    @Column(name = "profile_image")
    private String profileImage;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider")
    private AuthProvider authProvider;

    @Column(name = "provider_id")
    private String providerId;

    @Column(name = "mobile_verified")
    private Boolean mobileVerified=false;

    @Column(name = "email_verified")
    private Boolean emailVerified=false;

    @Column(name = "push_token")
    private String pushToken;

    /** true when the installed app has the V-One notification sounds; null or false = older app */
    @Column(name = "push_sounds")
    private Boolean pushSounds;

    @Column(name = "is_active")
    private Boolean active=true;

    @Column(name = "referral_code", unique = true, length = 12)
    private String referralCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "referred_by")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User referredBy;

    @Column(name = "create_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "service_otp", length = 6)
    private String serviceOtp;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (this.serviceOtp == null || this.serviceOtp.isBlank()) {
            this.serviceOtp = generateFourDigitOtp();
        }
    }

    private String generateFourDigitOtp() {
        int code = java.util.concurrent.ThreadLocalRandom.current().nextInt(0, 10000);
        return String.format("%04d", code);
    }

    @PreUpdate
    public void onUpdate(){
        updatedAt=LocalDateTime.now();
    }
}
