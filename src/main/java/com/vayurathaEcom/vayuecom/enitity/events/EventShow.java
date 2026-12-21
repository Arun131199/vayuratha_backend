package com.vayurathaEcom.vayuecom.enitity.events;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "event_shows")
public class EventShow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    private String subtitle;

    @Column(nullable = false)
    private String category; // LIGHT_SHOW, SWARM_DISPLAY, EXPO_DEMO

    @Column(nullable = false)
    private String eventDate;

    @Column(nullable = false)
    private String slotTime;

    @Column(nullable = false)
    private String venue;

    private String city;

    private BigDecimal startingPrice; // Optional starting quote

    @Column(length = 1000)
    private String bannerUrl;

    @Column(nullable = false)
    private String status; // DRAFT, PUBLISHED, CLOSED

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (active == null) active = true;
        if (status == null || status.isBlank()) status = "PUBLISHED";
        if (category == null || category.isBlank()) category = "LIGHT_SHOW";
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
