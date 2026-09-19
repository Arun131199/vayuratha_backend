package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import jakarta.persistence.*;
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
@Table(name = "course_enrollments")
@Builder
public class CourseEnrollment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "Id", order = 0,skip = true)
    private Long id;

    @Column(nullable = false, unique = true)
    @ExportColumn(header = "Enrollment ID",order = 1)
    private String enrollmentId;

    @Column
    @ExportColumn(header = "User ID", order = 2)
    private Long userId;

    @Column(nullable = false)
    @ExportColumn(header = "Full Name", order = 3)
    private String fullName;

    @Column(nullable = false)
    @ExportColumn(header = "Email", order = 4)
    private String email;

    @Column(nullable = false)
    @ExportColumn(header = "Mobile Number",order = 5)
    private String mobile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id",nullable = false)
    @ExportColumn(header = "Course",order =6 )
    private CoursesEntity course;

    @Column(nullable = false)
    @ExportColumn(header = "Progress %", order = 8)
    @Builder.Default
    private Integer progressPercent = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ExportColumn(header = "Status", order = 9)
    @Builder.Default
    private EnrollmentStatus status =EnrollmentStatus.PENDING;


    @Column(name = "certificate_url")
    @ExportColumn(header = "Certificate", order = 10)
    private String certificateUrl;

    @Column(name = "certificate_issued_at")
    private LocalDateTime certificateIssuedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "enrolled_at",updatable = false)
    @ExportColumn(header = "Enrolled At", order = 11)
    private LocalDateTime enrolledAt;

    @Column(name = "payment_id")
    @ExportColumn(header = "PaymentId", order = 12)
    private String paymentId;

    @Column(name = "payment_reference")
    @ExportColumn(header = "Payment Reference",order = 13)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status")@ExportColumn(header = "Payment Status",order = 14)
    @Builder.Default
    private com.vayurathaEcom.vayuecom.enums.PaymentStatus paymentStatus = com.vayurathaEcom.vayuecom.enums.PaymentStatus.PENDING;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    private String adminNotes;
}
