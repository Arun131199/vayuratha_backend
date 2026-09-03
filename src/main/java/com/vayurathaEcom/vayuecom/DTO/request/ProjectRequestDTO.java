package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.ProjectCategory;
import com.vayurathaEcom.vayuecom.enums.ProjectStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProjectRequestDTO {

    @NotBlank(message = "Project name is required")
    private String projectName;

    @NotBlank(message = "Description is required")
    private String description;

    @NotBlank(message = "Location is required")
    private String location;

    @NotNull(message = "Category is required")
    private ProjectCategory category;

    private ProjectStatus status;

    @NotNull(message = "Budget is required")
    private BigDecimal budget;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    private Integer progress;

    @Valid
    @NotNull(message = "Client details are required")
    private ClientInfoRequest client;

    private List<String> deliverables;

    private List<ProjectTeamMemberRequest> teamMembers;

    private List<ProjectMilestoneRequest> milestones;
}