package com.vayurathaEcom.vayuecom.controller.jobs;

import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.JobRequestResponse;
import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.UpdateJobRequestStatus;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.security.AccessGuard;
import com.vayurathaEcom.vayuecom.service.jobs.JobRequestService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class JobRequestController {

    private final JobRequestService service;
    private final AccessGuard accessGuard;

    /** A multipart form. Nothing is required here, so that who is asking is checked first; the service says what is missing. */
    @PostMapping("/jobs/requests")
    public ResponseEntity<ApiResponseDto<JobRequestResponse>> create(
            @RequestParam(value = "jobWanted", required = false) String jobWanted,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "email", required = false) String email,
            @RequestParam(value = "mobileNumber", required = false) String mobileNumber,
            @RequestParam(value = "message", required = false) String message,
            @RequestPart(value = "resume", required = false) MultipartFile resume) {
        Long userId = accessGuard.requireMobileUserId();
        return reply(HttpStatus.CREATED, "Job request sent",
                service.create(userId, jobWanted, name, email, mobileNumber, message, resume));
    }

    // --- Dashboard: Jobs > Job Requests (needs the Jobs permission, see SecurityConfig) ---

    @GetMapping("/admin/jobs/requests")
    public ResponseEntity<ApiResponseDto<List<JobRequestResponse>>> list() {
        return reply(HttpStatus.OK, "Job requests fetched", service.list());
    }

    @GetMapping("/admin/jobs/requests/{id}/resume")
    public ResponseEntity<ApiResponseDto<String>> resume(@PathVariable Long id) {
        return reply(HttpStatus.OK, "Resume link ready", service.resumeUrl(id));
    }

    @PatchMapping("/admin/jobs/requests/{id}/status")
    public ResponseEntity<ApiResponseDto<JobRequestResponse>> updateStatus(
            @PathVariable Long id, @Valid @RequestBody UpdateJobRequestStatus req) {
        return reply(HttpStatus.OK, "Job request updated", service.updateStatus(id, req.status()));
    }

    private static <T> ResponseEntity<ApiResponseDto<T>> reply(HttpStatus status, String message, T data) {
        return ResponseEntity.status(status).body(ApiResponseDto.<T>builder()
                .success(true).statusCode(status.value()).message(message).data(data).build());
    }
}
