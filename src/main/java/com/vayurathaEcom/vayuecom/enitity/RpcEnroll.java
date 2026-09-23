package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "rpc_enrollment")
public class RpcEnroll {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "ID",order = 0,skip = true)
    private Long id;

    @Column(unique = true)
    @ExportColumn(header = "Enrollment ID",order = 1)
    private String enrollmentId;

    @Column(nullable = false, unique = false)
    @ExportColumn(header = "Username",order = 2)
    private String username;

    @Email
    @Column(nullable = false)
    @ExportColumn(header = "Email",order = 3)
    private String email;

    @Column(nullable = false)
    @ExportColumn(header = "Mobile",order = 4)
    private String mobile;

    @Column(nullable=false)
    @ExportColumn(header = "Age",order = 5)
    private String age;

    @Column(nullable=false)
    @ExportColumn(header = "Gender",order = 6)
    private String gender;

    @Column(nullable=false)
    @ExportColumn(header = "Address",order = 7)
    private String address;

    @Column(nullable=false)
    @ExportColumn(header = "City",order = 8)
    private String city;

    @Column(nullable=false)
    @ExportColumn(header = "State",order = 9)
    private String state;

    @Column(nullable = false)
    @ExportColumn(header = "Postal Code",order = 10)
    private String postalCode;


    @Column(nullable=false)
    @ExportColumn(header = "Country",order = 11)
    private String country;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ExportColumn(header = "Status",order = 12)
    @Builder.Default
    private EnrollmentStatus status=EnrollmentStatus.PENDING;

    @Column(nullable=false,name = "created_at")
    @ExportColumn(header = "Created At",order = 13)
    private LocalDateTime createdAt;

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    @ExportColumn(header = "Admin notes",order = 14)
    private String adminNotes;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assigned_to", nullable = true)
    private CompanyUser assignedTo;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @PrePersist
    public void onCreate(){
        createdAt=LocalDateTime.now();
        updatedAt=LocalDateTime.now();
    }

    @PreUpdate
    public void onUpdate(){
        updatedAt=LocalDateTime.now();
    }

}