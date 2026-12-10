package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "course_batch_slots",
        schema = "ecom",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"course_id", "start_date"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CourseBatchSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private CoursesEntity course;

    @Column(name = "batch_name", nullable = false)
    private String batchName;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "max_students", nullable = false)
    @Builder.Default
    private Integer maxStudents = 30;

    @Column(name = "booked_students", nullable = false)
    @Builder.Default
    private Integer bookedStudents = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private SlotStatus status = SlotStatus.AVAILABLE;

    @Column(name = "batch_date", nullable = false)
    private LocalDate batchDate;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        if (batchDate == null && startDate != null) {
            batchDate = startDate;
        }
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}