package com.vayurathaEcom.vayuecom.enitity.businessHub;

import com.vayurathaEcom.vayuecom.enums.businessHub.BusinessEnquiryStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "business_enquiry",schema = "ecom")
@Builder
public class BusinessEnquiry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(length = 150)
    private String contactName;

    @Column(length = 150)
    private String contactEmail;

    @Column(length = 150)
    private String contactMobile;

    @Column(nullable = false, length = 150)
    private String serviceType;

    @Column(nullable = false,length = 200)
    private String organisation;

    @Column(nullable = false,length = 200)
    private String requirement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false,length = 40)
    @Builder.Default
    private BusinessEnquiryStatus status=BusinessEnquiryStatus.NEW;

    @Column(columnDefinition = "TEXT")
    private String adminNotes;

    @Column(name = "assigned_to_user_id")
    private Long assignedToUserId;

    @Column(name = "assigned_to_name", length = 150)
    private String assignedToName;

    @Column(name = "assigned_to_email", length = 150)
    private String assignedToEmail;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(nullable = false,updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate(){
        this.createdAt=LocalDateTime.now();
        this.updatedAt=LocalDateTime.now();
        if(this.status==null){
            this.status=BusinessEnquiryStatus.NEW;
        }
    }

    @PreUpdate
    protected void onUpdate(){
        this.updatedAt=LocalDateTime.now();
    }
}
