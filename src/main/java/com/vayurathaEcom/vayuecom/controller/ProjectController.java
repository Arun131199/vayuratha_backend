package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.ProjectMilestoneRequest;
import com.vayurathaEcom.vayuecom.DTO.request.ProjectRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.ProjectSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.request.UpdateProjectStatusRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.Project;
import com.vayurathaEcom.vayuecom.service.ProjectService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class ProjectController {

    private final ProjectService projectService;
    private final com.vayurathaEcom.vayuecom.security.AccessGuard accessGuard;

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> create(@Valid @RequestBody ProjectRequestDTO dto) {
        return ResponseEntity.ok(projectService.createProject(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> update(@PathVariable Long id, @Valid @RequestBody ProjectRequestDTO dto) {
        return ResponseEntity.ok(projectService.updateProject(id, dto));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(projectService.getProjectById(id));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll() {
        return ResponseEntity.ok(projectService.getAllProjects());
    }

    @PostMapping("/search")
    public ResponseEntity<ApiResponseDto<?>> search(@RequestBody ProjectSearchRequest request) {
        return ResponseEntity.ok(projectService.getProjectsFiltered(request));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponseDto<?>> getStats() {
        return ResponseEntity.ok(projectService.getStats());
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponseDto<?>> updateStatus(@PathVariable Long id, @RequestBody UpdateProjectStatusRequest request) {
        return ResponseEntity.ok(projectService.updateStatus(id, request));
    }

    @PostMapping("/{id}/milestones")
    public ResponseEntity<ApiResponseDto<?>> addMilestone(@PathVariable Long id, @RequestBody ProjectMilestoneRequest request) {
        // SecurityConfig has no rule for this path, so without this any logged-in customer could add one
        accessGuard.requirePermission("PROJECT_WRITE", "PROJECT_UPDATE");
        return ResponseEntity.ok(projectService.addMilestone(id, request));
    }

    @PatchMapping("/{id}/milestones/{milestoneId}")
    public ResponseEntity<ApiResponseDto<?>> updateMilestone(
            @PathVariable Long id,
            @PathVariable Long milestoneId,
            @RequestBody ProjectMilestoneRequest request) {
        return ResponseEntity.ok(projectService.updateMilestone(id, milestoneId, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(projectService.deleteProject(id));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> importFile(@RequestParam("file") MultipartFile file) {
        ImportResult<Project> result = projectService.importProjects(file);

        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message(String.format(
                                "Import done. Success: %d, Failed: %d",
                                result.getSuccessCount(),
                                result.getFailedCount()))
                        .data(result)
                        .build());
    }

    @GetMapping("/import/download-template")
    public ResponseEntity<byte[]> downloadTemplate() {
        String header = "ProjectName,Description,Location,Category,Budget,StartDate,EndDate,ClientCompany,ClientContactPerson,ClientPhone,ClientEmail,Deliverables\n";
        String sample = "Agricultural Land Survey,Aerial survey for crop monitoring,\"Coimbatore, Tamil Nadu\",AGRICULTURE,245000,2026-03-01,2026-03-15,Rajesh Agro Pvt Ltd,Rajesh Kumar,+91 98765 43210,rajesh@example.com,\"Aerial maps;Crop health report;Soil mapping\"\n";

        byte[] content = (header + sample).getBytes(java.nio.charset.StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=project_import_template.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(content);
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> export(@RequestBody ProjectSearchRequest request) {
        if (request.getExportType() == null) {
            return ResponseEntity.badRequest().build();
        }

        java.io.ByteArrayInputStream data = projectService.exportProjects(request);

        String filename = "projects_report." + switch (request.getExportType()) {
            case EXCEL -> "xlsx";
            case PDF -> "pdf";
            case CSV -> "csv";
        };
        String contentType = switch (request.getExportType()) {
            case EXCEL -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case PDF -> "application/pdf";
            case CSV -> "text/csv";
        };

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);
        headers.add(HttpHeaders.CONTENT_TYPE, contentType);

        try {
            return ResponseEntity.ok().headers(headers).body(data.readAllBytes());
        } catch (Exception e) {
            throw new RuntimeException("Projects could not be exported. Please try again", e);
        }
    }

    @GetMapping("/archived")
    public ResponseEntity<ApiResponseDto<?>> getArchived() {
        return ResponseEntity.ok(projectService.getArchivedProjects());
    }

    @PatchMapping("/{id}/restore")
    public ResponseEntity<ApiResponseDto<?>> restore(@PathVariable Long id) {
        return ResponseEntity.ok(projectService.restoreProject(id));
    }

    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<ApiResponseDto<?>> permanentDelete(@PathVariable Long id) {
        return ResponseEntity.ok(projectService.permanentlyDeleteProject(id));
    }
}