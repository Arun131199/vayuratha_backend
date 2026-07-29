package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "service_enrollment")
@Builder
public class ServiceEnrollment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "Id" ,order = 0,skip = true)
    private long id;

    @Column(nullable = false,unique = true)
    @ExportColumn(header = "Service Enrollment Id",order = 1)
    private String serviceEnrollmentId;

    @Column(nullable = false)
    @ExportColumn(header = "Full Name",order = 2)
    private String fullName;

    @Column(nullable = false)
    @ExportColumn(header = "Service Name",order = 3)
    private String serviceName;

    @Email
    @Column(nullable = false)
    @ExportColumn(header = "Email",order = 4)
    private String email;

    @Column(nullable = false)
    @ExportColumn(header = "Mobile Number",order = 5)
    private String mobileNumber;

    @Column(nullable = false)
    @ExportColumn(header = "Booking Date",order = 6)
    private String bookingDate;

    @Column(nullable = false)
    @ExportColumn(header = "Slot Time",order = 7)
    private String slotTime;

    @Column(nullable = false)
    @ExportColumn(header = "Address",order = 8)
    private String address;

    @Column(nullable = false)
    @ExportColumn(header = "Additional Notes",order = 9)
    private String additionalNotes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ExportColumn(header = "Status",order = 10)
    @Builder.Default
    private EnrollmentStatus status=EnrollmentStatus.PENDING;

    @CreationTimestamp
    @Column(nullable = false)
    @ExportColumn(header = "Created At",order = 11)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    @ExportColumn(header = "Updated At",order = 12)
    private LocalDateTime updatedAt;
}
