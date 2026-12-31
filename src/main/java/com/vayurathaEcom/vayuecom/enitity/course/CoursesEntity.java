package com.vayurathaEcom.vayuecom.enitity.course;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enums.CourseStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "courses")
@Builder
public class CoursesEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "Id", order = 0,skip = true)
    private Long id;

    @Column(nullable = false, unique = true)
    @ExportColumn(header = "Course ID", order = 1)
    private String courseId;

    @Column(nullable = false, unique = true)
    @ExportColumn(header = "Course Name", order = 2)
    private String courseName;

    @Column(nullable = false, unique = true)
    @ExportColumn(header = "Course Code", order = 3)
    private String courseCode;

    @Column(nullable = false,columnDefinition = "TEXT")
    @ExportColumn(header = "Description", order = 4)
    private String courseDescription;

    @Column(nullable = false)
    @ExportColumn(header = "Course Image", order = 5)
    private String courseImage;

    @Column(nullable = false,precision = 10, scale = 2)
    @ExportColumn(header = "Price", order = 6)
    private BigDecimal coursePrice;

    @Column(nullable = false)
    @ExportColumn(header = "Category", order = 7)
    private String courseCategory;

    @Column(nullable = false)
    @ExportColumn(header = "Duration", order = 8)
    private String courseDuration;

    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<CourseSchedule> courseSchedule = new java.util.ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ExportColumn(header = "Status", order = 9)
    @Builder.Default
    private CourseStatus courseStatus =CourseStatus.ACTIVE;

    @ElementCollection
    @CollectionTable(name = "course_highlights",joinColumns = @JoinColumn(name = "course_id"))
    @Column(name = "highlight",columnDefinition = "TEXT")
    @ExportColumn(header = "Highlights", order = 10)
    private List<String> courseHighlights;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    @ExportColumn(header = "course_category",order = 14)
    private CourseCategory category;

    @ElementCollection
    @CollectionTable(name = "course_learn_content",joinColumns = @JoinColumn(name = "course_id"))
    @Column(name = "content",columnDefinition = "TEXT")
    @ExportColumn(header = "Learn Content",order = 11)
    private List<String> courseLearnContent;

    @ElementCollection
    @CollectionTable(name = "course_media",joinColumns = @JoinColumn(name = "course_id"))
    @Column(name = "media_url",columnDefinition = "TEXT")
    private List<String> courseMedia;

    @Column(name = "display_order")
    private Integer displayOrder;

    /** A combo sells two other courses for one price. Empty for a normal course. */
    @Column(name = "combo_first_id")
    private Long comboFirstId;

    @Column(name = "combo_second_id")
    private Long comboSecondId;

    public boolean combo() {
        return comboFirstId != null;
    }

    /** RPC is booked with documents and an RPTO: every course of a category called "Remote Pilot..." or "RPC", or with "Remote Pilot" in its own name. */
    public boolean rpc() {
        String categories = courseCategory + " | " + (category == null ? "" : category.getName());
        return !combo() && (RPC_NAME.matcher(String.valueOf(courseName)).find() || RPC_CATEGORY.matcher(categories).find());
    }

    private static final java.util.regex.Pattern RPC_NAME =
            java.util.regex.Pattern.compile("remote\\s+pilot", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** What a customer may pay first to confirm the seat; the rest is paid later. Empty: full payment only.
     *  On an RPC course it is used instead of the RPTO's initial amount; empty: the RPTO's. */
    @Column(name = "initial_amount", precision = 10, scale = 2)
    private BigDecimal initialAmount;

    private static final java.util.regex.Pattern RPC_CATEGORY =
            java.util.regex.Pattern.compile("remote\\s+pilot|\\brpc\\b", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** Short label on the course in the app, e.g. "DGCA Approved". Empty: no label. */
    @Column(length = 30)
    private String tag;

    /** Shown next to the label on the course page, e.g. "300+ candidates". */
    @Column(name = "candidates_text", length = 30)
    private String candidatesText;

    @Column
    private String instructor;

    @Column
    @Builder.Default
    private Integer maxStudents = 30;

    @Column
    @Builder.Default
    private Integer enrolledCount = 0;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    @ExportColumn(header = "Created At", order = 12)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    @ExportColumn(header = "Updated At", order = 13)
    private LocalDateTime updatedAt;

}
