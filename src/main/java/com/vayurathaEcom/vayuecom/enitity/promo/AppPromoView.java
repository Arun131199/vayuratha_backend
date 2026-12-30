package com.vayurathaEcom.vayuecom.enitity.promo;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** One customer, one ad, one day. */
@Entity
@Table(name = "app_promo_views", schema = "ecom", uniqueConstraints = @UniqueConstraint(name = "uk_app_promo_views", columnNames = {"promo_id", "user_id", "seen_on"}))
@Getter
@Setter
@NoArgsConstructor
public class AppPromoView {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "promo_id", nullable = false)
    private Long promoId;
    @Column(name = "user_id", nullable = false)
    private Long userId;
    @Column(name = "seen_on", nullable = false)
    private LocalDate seenOn;
    @Column(nullable = false)
    private int views;
    @Column(nullable = false)
    private int taps;
}
