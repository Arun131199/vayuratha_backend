package com.vayurathaEcom.vayuecom.enitity.pilot;

import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotKycStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotTrainingStatus;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;


@Entity
@Table(name = "pilots",schema = "ecom")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Pilot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", unique = true)
    private Long userId;

    @Column(nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, unique = true, length = 20)
    private String mobile;

    @Column(length = 150)
    private String email;

    @Builder.Default
    private Boolean emailVerified = false;

    @Column(length = 64)
    private String emailVerifyTokenHash;

    private LocalDateTime emailVerifyExpiresAt;

    @Column(length = 1000)
    private String profileImage;

    @Column(length = 100)
    private String city;

    @Column(length = 150)
    private String area;

    @Column(length = 500)
    private String address;

    private Double lat;
    private Double lng;

    @Builder.Default
    private Integer serviceRadiusKm = 25;

    private Integer experienceYears;

    @Column(length = 60)
    private String licenseNumber;

    @Column(length = 120)
    private String droneModel;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PilotStatus status = PilotStatus.PENDING;

    @Column(length = 300)
    private String adminNote;

    private LocalDateTime approvedAt;

    // ---------- KYC ----------
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private com.vayurathaEcom.vayuecom.enums.pilots.PilotKycStatus kycStatus = PilotKycStatus.NOT_SUBMITTED;

    @Column(length = 300)
    private String kycNote;

    private LocalDateTime kycVerifiedAt;

    // ---------- Training ----------
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private PilotTrainingStatus trainingStatus = PilotTrainingStatus.NOT_BOOKED;

    private Long trainingSessionId;

    @Column(length = 60)
    private String trainingPaymentLinkId;

    @Column(length = 300)
    private String trainingPaymentLinkUrl;

    @Column(length = 60)
    private String trainingPaymentId;

    private BigDecimal trainingAmountPaid;
    private LocalDateTime trainingPaidAt;
    private LocalDateTime trainingCompletedAt;
    private Integer assessmentScore;

    // ---------- Duty ----------
    @Builder.Default
    private Boolean online = false;

    @Builder.Default
    private Double rating = 0.0;

    @Builder.Default
    private Integer ratingCount = 0;

    @Builder.Default
    private Integer completedJobs = 0;

    private LocalDateTime locationUpdatedAt;

    /** Daily working hours in Indian time; both empty means any time. */
    private java.time.LocalTime workFrom;
    private java.time.LocalTime workTo;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "pilot_specialities",
            joinColumns = @JoinColumn(name = "pilot_id"),
            inverseJoinColumns = @JoinColumn(name = "service_id")
    )
    @Builder.Default
    private List<ServiceEntity> specialities = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "drone_uin", length = 30)
    private String droneUin;

    @Enumerated(EnumType.STRING)
    @Column(name = "drone_uin_status", length = 20)
    private com.vayurathaEcom.vayuecom.enums.pilots.DroneUinStatus droneUinStatus;

    @Column(name = "push_token", length = 255)
    private String pushToken;

    @Column(name = "drone_uin_note", length = 500)
    private String droneUinNote;

    private java.time.LocalDateTime droneUinSubmittedAt;

    private java.time.LocalDateTime droneUinVerifiedAt;

    /** The pilot asked to delete the account. Everything is removed after the waiting time, unless the pilot signs in again. */
    private LocalDateTime deletionRequestedAt;

    /** The status to go back to when the pilot keeps the account. */
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private PilotStatus statusBeforeDeletion;
}