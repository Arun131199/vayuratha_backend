package com.vayurathaEcom.vayuecom.enitity.ventors;

import com.vayurathaEcom.vayuecom.enums.vendors.VendorStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "vendor",schema = "ecom")
@Builder
public class Vendor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String companyName;

    @Column(nullable = false)
    private String contactName;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String password;

    private String phone;
    private String gstNumber;
    private String panNumber;
    private String address;
    private String city;
    private String state;
    private String postalCode;
    private String logoUrl;

    // KYC & Bank verification details
    private String gstDocumentUrl;
    private String panDocumentUrl;
    private String bankProofUrl;
    private String licenseDocumentUrl;

    private String bankAccountNumber;
    private String ifscCode;
    private String accountHolderName;

    @Builder.Default
    private Boolean bankVerified = false;

    @Builder.Default
    private Boolean isTrustedBadge = false;

    @Column(precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal commissionPercent = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private VendorStatus status = VendorStatus.PENDING;

    private String rejectionReason;
    private Long verifiedByAdminId;
    private LocalDateTime verifiedAt;

    @Builder.Default
    private Boolean active = true;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
