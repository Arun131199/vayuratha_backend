package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.TaskDtos.*;
import com.vayurathaEcom.vayuecom.DTO.request.AddRemarkRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.service.taskServices.TaskService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class TaskController {

    private final TaskService taskService;
    private final CompanyUserRepository companyUserRepository;

    // --- ADMIN ENDPOINTS ---
    @GetMapping("/admin/tasks")
    public ResponseEntity<ApiResponseDto<List<TaskResponse>>> allTasks() {
        return ok("Tasks fetched", taskService.listAllTasks());
    }

    @GetMapping("/admin/tasks/assignees")
    public ResponseEntity<ApiResponseDto<List<AssigneeOption>>> assignees() {
        return ok("Assignees fetched", taskService.assignees());
    }

    @PostMapping("/admin/tasks")
    public ResponseEntity<ApiResponseDto<TaskResponse>> createTask(@Valid @RequestBody CreateTaskRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.<TaskResponse>builder()
                        .success(true)
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Task assigned")
                        .data(taskService.createTask(req, currentUsername()))
                        .build());
    }

    @DeleteMapping("/admin/tasks/{id}")
    public ResponseEntity<ApiResponseDto<Void>> deleteTask(@PathVariable Long id) {
        taskService.deleteTask(id);
        return ok("Task deleted", null);
    }

    // --- LOGGED-IN COMPANY USER ENDPOINTS ---
    @GetMapping("/tasks/my")
    public ResponseEntity<ApiResponseDto<List<TaskResponse>>> myTasks() {
        Long companyUserId = currentCompanyUserId();
        return ok("My tasks fetched", taskService.listMyTasks(companyUserId));
    }

    @PatchMapping("/tasks/{id}/status")
    public ResponseEntity<ApiResponseDto<TaskResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTaskStatusRequest req) {
        Long companyUserId = currentCompanyUserId();
        boolean isAdmin = hasAdminRole();
        return ok("Task status updated", taskService.updateStatus(id, req.status(), companyUserId, isAdmin));
    }

    @PostMapping("/tasks/{id}/remarks")
    public ResponseEntity<ApiResponseDto<TaskRemarkResponse>> addRemark(
            @PathVariable Long id,
            @Valid @RequestBody AddRemarkRequest req) {
        Long companyUserId = currentCompanyUserId();
        boolean isAdmin = hasAdminRole();
        return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponseDto.<TaskRemarkResponse>builder()
                        .success(true)
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Remark added")
                        .data(taskService.addRemark(id, req.getRemark(), companyUserId, isAdmin))
                        .build());
    }

    private String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "admin";
    }

    private boolean hasAdminRole() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ADMIN"));
    }

    private Long currentCompanyUserId() {
        String email = currentUsername();
        return companyUserRepository.findByEmail(email)
                .map(CompanyUser::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Company user not found"));
    }

    private <T> ResponseEntity<ApiResponseDto<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponseDto.<T>builder()
                .success(true)
                .statusCode(HttpStatus.OK.value())
                .message(message)
                .data(data)
                .build());
    }
}