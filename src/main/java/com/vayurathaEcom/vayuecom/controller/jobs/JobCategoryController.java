package com.vayurathaEcom.vayuecom.controller.jobs;

import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.JobCategoryRequest;
import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.JobCategoryResponse;
import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.JobPostingResponse;
import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.UpdateJobCategoryRequest;
import com.vayurathaEcom.vayuecom.DTO.request.CategoryReorderRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.jobs.JobCategoryService;
import com.vayurathaEcom.vayuecom.service.jobs.JobService;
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
public class JobCategoryController {
    private final JobCategoryService categoryService;
    private final JobService jobService;

    /** Customer app: visible categories only, in the order set on the dashboard. */
    @GetMapping("/jobs/categories")
    public ResponseEntity<ApiResponseDto<List<JobCategoryResponse>>> visibleCategories() {
        return respond(HttpStatus.OK, "Job categories fetched", categoryService.list(false));
    }

    @GetMapping("/admin/jobs/categories")
    public ResponseEntity<ApiResponseDto<List<JobCategoryResponse>>> allCategories() {
        requirePermission("JOB_READ");
        return respond(HttpStatus.OK, "Job categories fetched", categoryService.list(true));
    }

    @PostMapping("/admin/jobs/categories")
    public ResponseEntity<ApiResponseDto<JobCategoryResponse>> create(@Valid @RequestBody JobCategoryRequest req) {
        requirePermission("JOB_WRITE");
        return respond(HttpStatus.CREATED, "Job category created", categoryService.create(req));
    }

    @PutMapping("/admin/jobs/categories/reorder")
    public ResponseEntity<ApiResponseDto<List<JobCategoryResponse>>> reorder(@RequestBody CategoryReorderRequest req) {
        requirePermission("JOB_UPDATE");
        return respond(HttpStatus.OK, "Job categories reordered", categoryService.reorder(req.getCategoryIds()));
    }

    @PutMapping("/admin/jobs/categories/{id}")
    public ResponseEntity<ApiResponseDto<JobCategoryResponse>> update(
            @PathVariable Long id, @Valid @RequestBody JobCategoryRequest req) {
        requirePermission("JOB_UPDATE");
        return respond(HttpStatus.OK, "Job category updated", categoryService.update(id, req));
    }

    @DeleteMapping("/admin/jobs/categories/{id}")
    public ResponseEntity<ApiResponseDto<Void>> delete(@PathVariable Long id) {
        requirePermission("JOB_DELETE");
        categoryService.delete(id);
        return respond(HttpStatus.OK, "Job category deleted", null);
    }

    @PatchMapping("/admin/jobs/{jobId}/category")
    public ResponseEntity<ApiResponseDto<JobPostingResponse>> assignCategory(
            @PathVariable Long jobId, @RequestBody UpdateJobCategoryRequest req) {
        requirePermission("JOB_UPDATE");
        return respond(HttpStatus.OK, "Job category updated", jobService.updateJobCategory(jobId, req.categoryId()));
    }

    /** SecurityConfig permits /api/admin/** before its JOB rules are reached, so check here. */
    private static void requirePermission(String permission) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean allowed = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> ("PERMISSION_" + permission).equals(a.getAuthority())
                        || "ROLE_SUPER_ADMIN".equalsIgnoreCase(a.getAuthority())
                        || "ROLE_ADMIN".equalsIgnoreCase(a.getAuthority()));
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to do this");
        }
    }

    private static <T> ResponseEntity<ApiResponseDto<T>> respond(HttpStatus status, String message, T data) {
        return ResponseEntity.status(status).body(ApiResponseDto.<T>builder()
                .success(true)
                .statusCode(status.value())
                .message(message)
                .data(data)
                .build());
    }
}
