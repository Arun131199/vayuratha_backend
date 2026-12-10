package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.enums.StudentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "students", schema = "ecom")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    @ExportColumn(header = "Student Id",order = 1)
    private String studentId;

    @Column(nullable = false)
    @ExportColumn(header = "Name",order = 2)
    private String fullName;

    @Column(nullable = false)
    @ExportColumn(header = "Student Email",order = 3)
    private String email;

    @Column(nullable = false)
    @ExportColumn(header = "Student Mobile",order = 4)
    private String mobile;

    @Column
    @ExportColumn(header = "Emergency Contact",order = 5)
    private String emergencyContact;

    @Column(columnDefinition = "TEXT")
    @ExportColumn(header = "Address",order = 6)
    private String address;

    @Column(columnDefinition = "TEXT")
    @ExportColumn(header = "Additional Notes",order = 5)
    private String notes;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "course_id", nullable = true)
    private CoursesEntity course;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private StudentStatus status = StudentStatus.ENROLLED;

    @Column(nullable = false)
    @Builder.Default
    private Integer progressPercent = 0;

    @Column(nullable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    @Builder.Default
    private Boolean archived = false;

    @Column(name = "certificate_url")
    private String certificateUrl;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "enrolled_at", updatable = false)
    private LocalDateTime enrolledAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}