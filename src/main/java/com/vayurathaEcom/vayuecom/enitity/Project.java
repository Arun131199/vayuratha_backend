package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enums.ProjectCategory;
import com.vayurathaEcom.vayuecom.enums.ProjectStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "projects")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "Id", order = 0, skip = true)
    private Long id;

    @Column(nullable = false, unique = true, name = "project_code")
    @ExportColumn(header = "Project Code", order = 1)
    private String projectCode;

    @Column(nullable = false, name = "project_name")
    @ExportColumn(header = "Project Name", order = 2)
    private String projectName;

    @Column(nullable = false, columnDefinition = "TEXT")
    @ExportColumn(header = "Description", order = 3)
    private String description;

    @Column(nullable = false)
    @ExportColumn(header = "Location", order = 4)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ExportColumn(header = "Category", order = 5)
    private ProjectCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    @ExportColumn(header = "Status", order = 6)
    private ProjectStatus status = ProjectStatus.PLANNING;

    @Column(nullable = false, precision = 12, scale = 2)
    @ExportColumn(header = "Budget", order = 7)
    private BigDecimal budget;

    @Column(name = "start_date", nullable = false)
    @ExportColumn(header = "Start Date", order = 8)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    @ExportColumn(header = "End Date", order = 9)
    private LocalDate endDate;

    @Column(nullable = false)
    @Builder.Default
    @ExportColumn(header = "Progress %", order = 10)
    private Integer progress = 0;

    @Column(nullable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    @Builder.Default
    private Boolean archived = false;

    @Embedded
    private ClientInfo client;

    @ElementCollection
    @CollectionTable(name = "project_deliverables", joinColumns = @JoinColumn(name = "project_id"))
    @Column(name = "deliverable", columnDefinition = "TEXT")
    @Builder.Default
    private List<String> deliverables = new ArrayList<>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ProjectTeamMember> teamMembers = new ArrayList<>();

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ProjectMilestone> milestones = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    @ExportColumn(header = "Created At", order = 11)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    @ExportColumn(header = "Updated At", order = 12)
    private LocalDateTime updatedAt;
}