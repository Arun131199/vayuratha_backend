package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.ProjectCategory;
import com.vayurathaEcom.vayuecom.enums.ProjectStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProjectResponse {
    private Long id;
    private String projectCode;
    private String projectName;
    private String description;
    private String location;
    private ProjectCategory category;
    private ProjectStatus status;
    private BigDecimal budget;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer progress;
    private ClientInfoResponse client;
    private List<String> deliverables;
    private List<ProjectTeamMemberResponse> teamMembers;
    private List<ProjectMilestoneResponse> milestones;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}