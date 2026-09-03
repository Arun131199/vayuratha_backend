package com.vayurathaEcom.vayuecom.mapper;

import com.vayurathaEcom.vayuecom.DTO.response.ClientInfoResponse;
import com.vayurathaEcom.vayuecom.DTO.response.ProjectMilestoneResponse;
import com.vayurathaEcom.vayuecom.DTO.response.ProjectResponse;
import com.vayurathaEcom.vayuecom.DTO.response.ProjectTeamMemberResponse;
import com.vayurathaEcom.vayuecom.enitity.Project;
import com.vayurathaEcom.vayuecom.enitity.ProjectMilestone;
import com.vayurathaEcom.vayuecom.enitity.ProjectTeamMember;

import java.util.List;

public class ProjectMapper {
    private ProjectMapper() {}

    public static ProjectResponse toResponse(Project project) {
        ClientInfoResponse clientInfoResponse = null;
        if (project.getClient() != null) {
            clientInfoResponse = ClientInfoResponse.builder()
                    .company(project.getClient().getCompany())
                    .contactPerson(project.getClient().getContactPerson())
                    .phone(project.getClient().getPhone())
                    .email(project.getClient().getEmail())
                    .build();
        }

        List<ProjectTeamMemberResponse> teamMembers = project.getTeamMembers() == null ? List.of() :
                project.getTeamMembers().stream()
                .map(ProjectMapper::toTeamMemberResponse)
                .toList();

        List<ProjectMilestoneResponse> milestones = project.getMilestones() == null ? List.of() :
                project.getMilestones().stream()
                .map(ProjectMapper::toMilestoneResponse)
                .toList();

        return ProjectResponse.builder()
                .id(project.getId())
                .projectCode(project.getProjectCode())
                .projectName(project.getProjectName())
                .description(project.getDescription())
                .location(project.getLocation())
                .category(project.getCategory())
                .status(project.getStatus())
                .budget(project.getBudget())
                .startDate(project.getStartDate())
                .endDate(project.getEndDate())
                .progress(project.getProgress())
                .client(clientInfoResponse)
                .deliverables(project.getDeliverables())
                .teamMembers(teamMembers)
                .milestones(milestones)
                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .build();
    }

    private static ProjectTeamMemberResponse toTeamMemberResponse(ProjectTeamMember member) {
        return ProjectTeamMemberResponse.builder()
                .id(member.getId())
                .initials(member.getInitials() != null ? member.getInitials() :
                        initialsFromName(member.getName()))
                .name(member.getName())
                .role(member.getRole())
                .build();
    }

    private static ProjectMilestoneResponse toMilestoneResponse(ProjectMilestone milestone) {
        return ProjectMilestoneResponse.builder()
                .id(milestone.getId())
                .title(milestone.getTitle())
                .status(milestone.getStatus())
                .date(milestone.getDate())
                .build();
    }

    public static String initialsFromName(String name) {
        if (name == null || name.isBlank()) return "";
        String[] parts = name.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!p.isEmpty()) sb.append(Character.toUpperCase(p.charAt(0)));
        }
        return sb.length() > 3 ? sb.substring(0, 3) : sb.toString();
    }
}