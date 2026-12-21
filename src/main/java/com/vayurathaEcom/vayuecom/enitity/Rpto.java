package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A training centre (Remote Pilot Training Organisation). Every RPC batch belongs to one. */
@Entity
@Table(name = "rptos", schema = "ecom")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Rpto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "approval_number", length = 100)
    private String approvalNumber;

    @Column(length = 500)
    private String address;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(name = "postal_code", length = 10)
    private String postalCode;

    @Column(length = 20)
    private String phone;

    @Column(name = "image_url", length = 1000)
    private String imageUrl;

    /** Google Maps link staff pasted. The location below is read from it. */
    @Column(name = "map_url", length = 1000)
    private String mapUrl;

    private Double latitude;
    private Double longitude;

    /** Full course fee in rupees. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal fee;

    /** Amount that confirms the seat when the student pays the rest later. Null: full payment only. */
    @Column(name = "initial_amount", precision = 12, scale = 2)
    private BigDecimal initialAmount;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Holds the batches made before RPTOs existed. Old app versions only see this one. */
    @Column(name = "main_rpto", nullable = false)
    private boolean mainRpto;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
