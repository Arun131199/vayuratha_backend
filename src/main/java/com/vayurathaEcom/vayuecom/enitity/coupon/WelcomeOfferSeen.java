package com.vayurathaEcom.vayuecom.enitity.coupon;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A user has seen (claimed or closed) the welcome popup of this coupon, so it isn't shown again. */
@Entity
@Table(name = "welcome_offer_seen", schema = "ecom",
        uniqueConstraints = @UniqueConstraint(name = "uk_welcome_offer_seen", columnNames = {"user_id", "coupon_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WelcomeOfferSeen {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "coupon_id", nullable = false)
    private Long couponId;

    @Builder.Default
    @Column(nullable = false)
    private boolean claimed = false;

    @Column(name = "seen_at", nullable = false)
    private LocalDateTime seenAt;
}
