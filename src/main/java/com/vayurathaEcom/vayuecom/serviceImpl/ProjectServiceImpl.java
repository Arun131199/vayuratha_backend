package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.PageResponse;
import com.vayurathaEcom.vayuecom.DTO.response.ProjectResponse;
import com.vayurathaEcom.vayuecom.DTO.response.ProjectStatsResponse;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.ClientInfo;
import com.vayurathaEcom.vayuecom.enitity.Project;
import com.vayurathaEcom.vayuecom.enitity.ProjectMilestone;
import com.vayurathaEcom.vayuecom.enitity.ProjectTeamMember;
import com.vayurathaEcom.vayuecom.enums.MilestoneStatus;
import com.vayurathaEcom.vayuecom.enums.ProjectCategory;
import com.vayurathaEcom.vayuecom.enums.ProjectStatus;
import com.vayurathaEcom.vayuecom.mapper.ProjectMapper;
import com.vayurathaEcom.vayuecom.repository.ProjectRepository;
import com.vayurathaEcom.vayuecom.service.ProjectService;
import com.vayurathaEcom.vayuecom.specification.ProjectSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepo;
    private final FileExportImportService fileService;

    @Override
    @Transactional
    public ApiResponseDto<?> createProject(ProjectRequestDTO dto) {
        String projectCode = generateProjectCode();

        Project project = Project.builder()
                .projectCode(projectCode)
                .projectName(dto.getProjectName())
                .description(dto.getDescription())
                .location(dto.getLocation())
                .category(dto.getCategory())
                .status(dto.getStatus() != null ? dto.getStatus() : ProjectStatus.PLANNING)
                .budget(dto.getBudget())
                .startDate(dto.getStartDate())
                .endDate(dto.getEndDate())
                .progress(dto.getProgress() != null ? dto.getProgress() : 0)
                .client(ClientInfo.builder()
                        .company(dto.getClient().getCompany())
                        .contactPerson(dto.getClient().getContactPerson())
                        .phone(dto.getClient().getPhone())
                        .email(dto.getClient().getEmail())
                        .build())
                .deliverables(dto.getDeliverables() != null ? dto.getDeliverables() : new ArrayList<>())
                .build();

        attachTeamMembers(project, dto.getTeamMembers());
        attachMilestones(project, dto.getMilestones());

        Project saved = projectRepo.save(project);
        log.info("Project created: {}", projectCode);

        return success(201, "Project created successfully", ProjectMapper.toResponse(saved));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateProject(Long id, ProjectRequestDTO dto) {
        Project project = projectRepo.findById(id).orElse(null);
        if (project == null) {
            return error(404, "Project not found");
        }

        project.setProjectName(dto.getProjectName());
        project.setDescription(dto.getDescription());
        project.setLocation(dto.getLocation());
        project.setCategory(dto.getCategory());
        if (dto.getStatus() != null) {
            project.setStatus(dto.getStatus());
        }
        project.setBudget(dto.getBudget());
        project.setStartDate(dto.getStartDate());
        project.setEndDate(dto.getEndDate());
        if (dto.getProgress() != null) {
            project.setProgress(dto.getProgress());
        }

        if (dto.getClient() != null) {
            project.setClient(ClientInfo.builder()
                    .company(dto.getClient().getCompany())
                    .contactPerson(dto.getClient().getContactPerson())
                    .phone(dto.getClient().getPhone())
                    .email(dto.getClient().getEmail())
                    .build());
        }

        if (dto.getDeliverables() != null) {
            project.getDeliverables().clear();
            project.getDeliverables().addAll(dto.getDeliverables());
        }

        if (dto.getTeamMembers() != null) {
            project.getTeamMembers().clear();
            attachTeamMembers(project, dto.getTeamMembers());
        }

        if (dto.getMilestones() != null) {
            project.getMilestones().clear();
            attachMilestones(project, dto.getMilestones());
        }

        Project saved = projectRepo.save(project);
        log.info("Project updated: {}", project.getProjectCode());

        return success(200, "Project updated successfully", ProjectMapper.toResponse(saved));
    }

    @Override
    public ApiResponseDto<?> getProjectById(Long id) {
        Project project = projectRepo.findById(id).orElse(null);
        if (project == null) {
            return error(404, "Project not found");
        }
        return success(200, "Project fetched successfully", ProjectMapper.toResponse(project));
    }

    @Override
    public ApiResponseDto<?> getAllProjects() {
        List<Project> projects = projectRepo.findByArchivedFalseOrderByCreatedAtDesc();
        return success(200, "Projects fetched: " + projects.size(),
                projects.stream().map(ProjectMapper::toResponse).toList());
    }

    @Override
    public ApiResponseDto<?> getProjectsFiltered(ProjectSearchRequest request) {
        int page = request.getPage() != null ? request.getPage() : 0;
        int size = request.getSize() != null ? request.getSize() : 20;
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        var result = projectRepo.findAll(ProjectSpecification.search(request), pageable);

        PageResponse<ProjectResponse> pageResponse = PageResponse.<ProjectResponse>builder()
                .content(result.getContent().stream().map(ProjectMapper::toResponse).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .first(result.isFirst())
                .last(result.isLast())
                .build();

        return success(200, "Projects fetched: " + result.getTotalElements(), pageResponse);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteProject(Long id) {
        Project project = projectRepo.findById(id).orElse(null);
        if (project == null) {
            return error(404, "Project not found");
        }
        project.setArchived(true);
        projectRepo.save(project);
        log.info("Project archived: {}", project.getProjectCode());
        return success(200, "Project '" + project.getProjectName() + "' archived successfully", null);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> restoreProject(Long id) {
        Project project = projectRepo.findById(id).orElse(null);
        if (project == null) {
            return error(404, "Project not found");
        }
        project.setArchived(false);
        Project saved = projectRepo.save(project);
        log.info("Project restored: {}", project.getProjectCode());
        return success(200, "Project '" + project.getProjectName() + "' restored successfully", ProjectMapper.toResponse(saved));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> permanentlyDeleteProject(Long id) {
        Project project = projectRepo.findById(id).orElse(null);
        if (project == null) {
            return error(404, "Project not found");
        }
        String name = project.getProjectName();
        projectRepo.delete(project);
        log.info("Project permanently deleted: {}", id);
        return success(200, "Project '" + name + "' permanently deleted", null);
    }

    @Override
    public ApiResponseDto<?> getArchivedProjects() {
        List<Project> projects = projectRepo.findByArchivedTrue();
        return success(200, "Archived projects: " + projects.size(),
                projects.stream().map(ProjectMapper::toResponse).toList());
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateStatus(Long id, UpdateProjectStatusRequest request) {
        Project project = projectRepo.findById(id).orElse(null);
        if (project == null) {
            return error(404, "Project not found");
        }
        if (request.getStatus() != null) {
            project.setStatus(request.getStatus());
        }
        if (request.getProgress() != null) {
            project.setProgress(request.getProgress());
        }
        Project saved = projectRepo.save(project);
        return success(200, "Project status updated successfully", ProjectMapper.toResponse(saved));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> addMilestone(Long id, ProjectMilestoneRequest request) {
        Project project = projectRepo.findById(id).orElse(null);
        if (project == null) {
            return error(404, "Project not found");
        }

        ProjectMilestone milestone = ProjectMilestone.builder()
                .project(project)
                .title(request.getTitle())
                .status(request.getStatus() != null ? request.getStatus() : MilestoneStatus.PENDING)
                .date(request.getDate())
                .build();

        project.getMilestones().add(milestone);
        Project saved = projectRepo.save(project);

        return success(201, "Milestone added successfully", ProjectMapper.toResponse(saved));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateMilestone(Long id, Long milestoneId, ProjectMilestoneRequest request) {
        Project project = projectRepo.findById(id).orElse(null);
        if (project == null) {
            return error(404, "Project not found");
        }

        Optional<ProjectMilestone> milestoneOpt = project.getMilestones().stream()
                .filter(m -> m.getId().equals(milestoneId))
                .findFirst();

        if (milestoneOpt.isEmpty()) {
            return error(404, "Milestone not found");
        }

        ProjectMilestone milestone = milestoneOpt.get();
        if (request.getTitle() != null) milestone.setTitle(request.getTitle());
        if (request.getStatus() != null) milestone.setStatus(request.getStatus());
        if (request.getDate() != null) milestone.setDate(request.getDate());

        Project saved = projectRepo.save(project);
        return success(200, "Milestone updated successfully", ProjectMapper.toResponse(saved));
    }

    @Override
    public ApiResponseDto<?> getStats() {
        long total = projectRepo.countByArchivedFalse();
        long ongoing = projectRepo.countByStatusAndArchivedFalse(ProjectStatus.IN_PROGRESS);
        long completed = projectRepo.countByStatusAndArchivedFalse(ProjectStatus.COMPLETED);
        BigDecimal totalRevenue = projectRepo.sumBudgetByStatus(ProjectStatus.COMPLETED);

        ProjectStatsResponse stats = ProjectStatsResponse.builder()
                .totalProjects(total)
                .ongoing(ongoing)
                .completed(completed)
                .totalRevenue(totalRevenue != null ? totalRevenue : BigDecimal.ZERO)
                .build();

        return success(200, "Project stats fetched successfully", stats);
    }

    @Override
    public ImportResult<Project> importProjects(MultipartFile file) {

        GenericImporter.RowMapper<Project> mapper = new GenericImporter.RowMapper<>() {
            @Override
            public Project mapExcelRow(Row row, int rowNum) throws Exception {
                return parseProjectRow(rowNum,
                        getCellStr(row, 0),  // Project Name
                        getCellStr(row, 1),  // Description
                        getCellStr(row, 2),  // Location
                        getCellStr(row, 3),  // Category
                        getCellStr(row, 4),  // Budget
                        getCellStr(row, 5),  // Start Date (yyyy-MM-dd)
                        getCellStr(row, 6),  // End Date (yyyy-MM-dd)
                        getCellStr(row, 7),  // Client Company
                        getCellStr(row, 8),  // Client Contact Person
                        getCellStr(row, 9),  // Client Phone
                        getCellStr(row, 10), // Client Email
                        getCellStr(row, 11)  // Deliverables (semicolon separated)
                );
            }

            @Override
            public Project mapCsvRow(String[] cols, int rowNum) throws Exception {
                return parseProjectRow(rowNum,
                        getCol(cols, 0), getCol(cols, 1), getCol(cols, 2), getCol(cols, 3),
                        getCol(cols, 4), getCol(cols, 5), getCol(cols, 6), getCol(cols, 7),
                        getCol(cols, 8), getCol(cols, 9), getCol(cols, 10), getCol(cols, 11)
                );
            }

            private String getCol(String[] cols, int i) {
                return i < cols.length ? cols[i].trim() : "";
            }
        };

        GenericImporter.DuplicateChecker<Project> checker = (item, existing) -> {
            for (Project p : existing) {
                if (p.getProjectName().equalsIgnoreCase(item.getProjectName())
                        && p.getClient().getEmail().equalsIgnoreCase(item.getClient().getEmail())) {
                    return "Duplicate project in file: " + item.getProjectName();
                }
            }
            return null;
        };

        ImportResult<Project> result = fileService.importFile(file, mapper, checker);

        if (!result.getSuccessItems().isEmpty()) {
            java.util.Set<String> usedCodes = new java.util.HashSet<>();
            List<Project> withCodes = result.getSuccessItems().stream()
                    .map(p -> {
                        String code = generateProjectCode(usedCodes);
                        usedCodes.add(code);
                        p.setProjectCode(code);
                        return p;
                    })
                    .toList();
            projectRepo.saveAll(withCodes);
            log.info("Imported {} projects", result.getSuccessCount());
        }

        return result;
    }

    private Project parseProjectRow(int rowNum, String projectName, String description, String location,
                                    String categoryStr, String budgetStr, String startDateStr, String endDateStr,
                                    String clientCompany, String clientContactPerson, String clientPhone,
                                    String clientEmail, String deliverablesStr) {

        if (projectName == null || projectName.isBlank()) {
            throw new RuntimeException("Project Name is required");
        }
        if (location == null || location.isBlank()) {
            throw new RuntimeException("Location is required");
        }
        if (categoryStr == null || categoryStr.isBlank()) {
            throw new RuntimeException("Category is required");
        }
        if (budgetStr == null || budgetStr.isBlank()) {
            throw new RuntimeException("Budget is required");
        }
        if (startDateStr == null || startDateStr.isBlank()) {
            throw new RuntimeException("Start Date is required");
        }
        if (endDateStr == null || endDateStr.isBlank()) {
            throw new RuntimeException("End Date is required");
        }
        if (clientCompany == null || clientCompany.isBlank()) {
            throw new RuntimeException("Client Company is required");
        }
        if (clientEmail == null || clientEmail.isBlank()) {
            throw new RuntimeException("Client Email is required");
        }

        ProjectCategory category;
        try {
            category = ProjectCategory.valueOf(categoryStr.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid Category: " + categoryStr);
        }

        BigDecimal budget;
        try {
            budget = new BigDecimal(budgetStr.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            throw new RuntimeException("Invalid Budget: " + budgetStr);
        }

        LocalDate startDate;
        LocalDate endDate;
        try {
            startDate = LocalDate.parse(startDateStr.trim());
            endDate = LocalDate.parse(endDateStr.trim());
        } catch (Exception e) {
            throw new RuntimeException("Dates must be in yyyy-MM-dd format");
        }

        List<String> deliverables = (deliverablesStr == null || deliverablesStr.isBlank())
                ? new ArrayList<>()
                : List.of(deliverablesStr.split(";")).stream().map(String::trim).filter(s -> !s.isEmpty()).toList();

        return Project.builder()
                .projectName(projectName)
                .description(description != null ? description : "")
                .location(location)
                .category(category)
                .status(ProjectStatus.PLANNING)
                .budget(budget)
                .startDate(startDate)
                .endDate(endDate)
                .progress(0)
                .client(ClientInfo.builder()
                        .company(clientCompany)
                        .contactPerson(clientContactPerson != null ? clientContactPerson : "")
                        .phone(clientPhone != null ? clientPhone : "")
                        .email(clientEmail)
                        .build())
                .deliverables(new ArrayList<>(deliverables))
                .build();
    }

    private String getCellStr(Row row, int col) {
        Cell cell = row.getCell(col, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null) return "";

        return com.vayurathaEcom.vayuecom.component.imports.GenericImporter.cellToString(cell);
    }

    @Override
    public ByteArrayInputStream exportProjects(ProjectSearchRequest request) {
        if (request.getExportType() == null) {
            throw new RuntimeException("Export type is required please select one (Excel,Pdf,Csv)");
        }

        List<Project> data = request.getProjectCodes() != null && !request.getProjectCodes().isEmpty()
                ? projectRepo.findByProjectCodeIn(request.getProjectCodes())
                : projectRepo.findAll(ProjectSpecification.search(request));

        if (data.isEmpty()) {
            throw new RuntimeException("No project found to export");
        }

        log.info("Exporting {} projects", data.size());

        return fileService.export(
                data,
                request.getExportType(),
                "Vayuratha Private Limited",
                "Project Report",
                Project.class
        );
    }

    private void attachTeamMembers(Project project, List<ProjectTeamMemberRequest> members) {
        if (members == null) return;
        for (ProjectTeamMemberRequest m : members) {
            String initials = (m.getInitials() != null && !m.getInitials().isBlank())
                    ? m.getInitials()
                    : ProjectMapper.initialsFromName(m.getName());
            project.getTeamMembers().add(
                    ProjectTeamMember.builder()
                            .project(project)
                            .initials(initials)
                            .name(m.getName())
                            .role(m.getRole())
                            .build()
            );
        }
    }

    private void attachMilestones(Project project, List<ProjectMilestoneRequest> milestones) {
        if (milestones == null) return;
        for (ProjectMilestoneRequest m : milestones) {
            project.getMilestones().add(
                    ProjectMilestone.builder()
                            .project(project)
                            .title(m.getTitle())
                            .status(m.getStatus() != null ? m.getStatus() : MilestoneStatus.PENDING)
                            .date(m.getDate())
                            .build()
            );
        }
    }

    private String generateProjectCode() {
        return generateProjectCode(java.util.Set.of());
    }

    private String generateProjectCode(java.util.Set<String> excludeCodes) {
        long count = projectRepo.count() + 1;
        String candidate;
        do {
            candidate = String.format("PAC%03d", count);
            count++;
        } while (projectRepo.existsByProjectCode(candidate) || excludeCodes.contains(candidate));
        return candidate;
    }

    private ApiResponseDto<?> success(int code, String msg, Object data) {
        return ApiResponseDto.builder().success(true).statusCode(code).message(msg).data(data).build();
    }

    private ApiResponseDto<?> error(int code, String msg) {
        return ApiResponseDto.builder().success(false).statusCode(code).message(msg).build();
    }
}