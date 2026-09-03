package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.ProjectMilestoneRequest;
import com.vayurathaEcom.vayuecom.DTO.request.ProjectRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.ProjectSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.request.UpdateProjectStatusRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.Project;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;

public interface ProjectService {
    ApiResponseDto<?> createProject(ProjectRequestDTO dto);
    ApiResponseDto<?> updateProject(Long id, ProjectRequestDTO dto);
    ApiResponseDto<?> getProjectById(Long id);
    ApiResponseDto<?> getAllProjects();
    ApiResponseDto<?> getProjectsFiltered(ProjectSearchRequest request);
    ApiResponseDto<?> deleteProject(Long id);
    ApiResponseDto<?> updateStatus(Long id, UpdateProjectStatusRequest request);
    ApiResponseDto<?> addMilestone(Long id, ProjectMilestoneRequest request);
    ApiResponseDto<?> updateMilestone(Long id, Long milestoneId, ProjectMilestoneRequest request);
    ApiResponseDto<?> getStats();
    ImportResult<Project> importProjects(MultipartFile file);
    ByteArrayInputStream exportProjects(ProjectSearchRequest request);
    ApiResponseDto<?> getArchivedProjects();
    ApiResponseDto<?> restoreProject(Long id);
    ApiResponseDto<?> permanentlyDeleteProject(Long id);
}