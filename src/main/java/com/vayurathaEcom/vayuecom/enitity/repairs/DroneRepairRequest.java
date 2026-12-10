package com.vayurathaEcom.vayuecom.enitity.repairs;

import com.vayurathaEcom.vayuecom.enums.repair.RepairStatus;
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
@Table(name = "drone_repair_request",schema = "ecom")
public class DroneRepairRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(length = 150)
    private String customerName;

    @Column(length = 150)
    private String customerEmail;

    @Column(length = 30)
    private String customerMobile;

    @Column(nullable = false, length = 100)
    private String droneModel;

    @Column(nullable = false, length = 100)
    private String problemType;

    @Column(length = 500)
    private String description;

    @Column(nullable = false, length = 50)
    private String serviceMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private RepairStatus status = RepairStatus.PENDING;

    @Column(precision = 12, scale = 2)
    private BigDecimal estimatedCost;

    @Column(length = 500)
    private String adminRemarks;

    @Column(name = "assigned_to_user_id")
    private Long assignedToUserId;

    @Column(name = "assigned_to_name", length = 150)
    private String assignedToName;

    @Column(name = "assigned_to_email", length = 150)
    private String assignedToEmail;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = RepairStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

}
