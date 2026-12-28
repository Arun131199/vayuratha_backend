package com.vayurathaEcom.vayuecom.controller.jobs;

import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.jobs.JobService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RequestMapping("/api")
@RestController
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class JobController {
    private final JobService jobService;
    private final com.vayurathaEcom.vayuecom.service.jobs.JobAlertService jobAlertService;
    private final UserRepository userRepository;
    private final com.vayurathaEcom.vayuecom.service.jobs.JobTestService jobTestService;
    private final com.vayurathaEcom.vayuecom.security.AccessGuard accessGuard;

    @GetMapping("/jobs")
    public ResponseEntity<ApiResponseDto<List<JobPostingResponse>>> openJobs() {
        Long userId = optionalCurrentUserId();
        return ok("Open jobs fetched", jobService.listOpenJobs(userId));
    }

    /** Website job page (linked from ads), open without login. */
    @GetMapping("/jobs/public")
    public ResponseEntity<ApiResponseDto<List<PublicJobResponse>>> publicJobs() {
        return ok("Open jobs fetched", jobService.listPublicJobs());
    }

    @PostMapping(value = "/jobs/{jobId}/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<JobApplicationResponse>> applyJob(
            @PathVariable Long jobId,
            @RequestPart("resume") MultipartFile resume,
            @RequestParam("name") String name,
            @RequestParam("email") String email,
            @RequestParam("mobileNumber") String mobileNumber,
            @RequestParam("gender") String gender,
            @RequestParam(value = "portfolioUrl", required = false) String portfolioUrl,
            @RequestParam(value = "coverNote", required = false) String coverNote
    ) {
        Long userId = requiredCurrentUserId();
        JobApplicationResponse created = jobService.applyForJob(
                jobId, userId, resume, name, email, mobileNumber, gender, portfolioUrl, coverNote
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.<JobApplicationResponse>builder()
                        .success(true)
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Application submitted with PDF resume")
                        .data(created)
                        .build());
    }

    @GetMapping("/jobs/my-applications")
    public ResponseEntity<ApiResponseDto<List<JobApplicationResponse>>> myApplications() {
        Long userId = requiredCurrentUserId();
        return ok("My job applications fetched", jobService.listMyApplications(userId));
    }

    // --- Step 2: the job test, taken in the app (customer token only, and only their own application) ---

    @PostMapping("/jobs/applications/{applicationId}/test/start")
    public ResponseEntity<ApiResponseDto<com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.StartAttemptResponse>> startJobTest(
            @PathVariable Long applicationId) {
        return ok("Test started", jobTestService.start(accessGuard.requireMobileUserId(), applicationId));
    }

    @PostMapping("/jobs/applications/{applicationId}/test/submit")
    public ResponseEntity<ApiResponseDto<JobTestSubmitted>> submitJobTest(
            @PathVariable Long applicationId,
            @RequestBody(required = false) com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.SubmitRequest req) {
        // who is asking is checked before the body: a missing answer list just counts as no answers
        Long userId = accessGuard.requireMobileUserId();
        JobTestSubmitted done = jobTestService.submit(userId, applicationId, req);
        return ok(done.message(), done);
    }

    // --- ADMIN ENDPOINTS ---

    /** Tests marked "job test" in the Tests module, for the job form. */
    @GetMapping("/admin/jobs/tests")
    public ResponseEntity<ApiResponseDto<List<JobTestOption>>> jobTests() {
        return ok("Job tests fetched", jobService.listJobTests());
    }

    /** Pass or fail one hiring step: online interview, test, in-person interview. */
    @PatchMapping("/admin/jobs/applications/{applicationId}/stage")
    public ResponseEntity<ApiResponseDto<JobApplicationResponse>> updateStage(
            @PathVariable Long applicationId,
            @Valid @RequestBody UpdateStageRequest req) {
        return ok("Hiring step updated", jobService.updateStage(applicationId, req));
    }
    @GetMapping("/admin/jobs")
    public ResponseEntity<ApiResponseDto<List<JobPostingResponse>>> allJobs() {
        return ok("All jobs fetched", jobService.listAllJobsForAdmin());
    }

    @PostMapping("/admin/jobs")
    public ResponseEntity<ApiResponseDto<JobPostingResponse>> createJob(@Valid @RequestBody CreateJobRequest req) {
        JobPostingResponse job = jobService.createJob(req, currentUsername());
        jobAlertService.newJobPosted(job.id(), currentUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.<JobPostingResponse>builder()
                        .success(true)
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Job posted")
                        .data(job)
                        .build());
    }

    /** Edits the job's details. Status, archive state and applicants are not touched. */
    @PutMapping("/admin/jobs/{jobId}")
    public ResponseEntity<ApiResponseDto<JobPostingResponse>> updateJob(
            @PathVariable Long jobId,
            @Valid @RequestBody CreateJobRequest req
    ) {
        return ok("Job updated", jobService.updateJob(jobId, req));
    }

    @PatchMapping("/admin/jobs/{jobId}/status")
    public ResponseEntity<ApiResponseDto<JobPostingResponse>> updateJobStatus(
            @PathVariable Long jobId,
            @Valid @RequestBody UpdateJobStatusRequest req
    ) {
        return ok("Job status updated", jobService.updateJobStatus(jobId, req.status()));
    }

    @PatchMapping("/admin/jobs/{jobId}/test")
    public ResponseEntity<ApiResponseDto<JobPostingResponse>> updateJobTest(
            @PathVariable Long jobId, @RequestBody UpdateJobTestRequest req) {
        return ok("Job test updated", jobService.updateJobTest(jobId, req.testId()));
    }

    @GetMapping("/admin/jobs/archived")
    public ResponseEntity<ApiResponseDto<List<JobPostingResponse>>> archivedJobs() {
        return ok("Archived jobs fetched", jobService.listArchivedJobsForAdmin());
    }

    @PatchMapping("/admin/jobs/{jobId}/archive")
    public ResponseEntity<ApiResponseDto<JobPostingResponse>> archiveJob(@PathVariable Long jobId) {
        return ok("Job archived", jobService.archiveJob(jobId));
    }

    @PatchMapping("/admin/jobs/{jobId}/restore")
    public ResponseEntity<ApiResponseDto<JobPostingResponse>> restoreJob(@PathVariable Long jobId) {
        return ok("Job restored", jobService.restoreJob(jobId));
    }

    @DeleteMapping("/admin/jobs/{jobId}")
    public ResponseEntity<ApiResponseDto<Void>> deleteJob(@PathVariable Long jobId) {
        jobService.deleteJob(jobId);
        return ok("Job deleted successfully", null);
    }

    @GetMapping("/admin/jobs/{jobId}/applications")
    public ResponseEntity<ApiResponseDto<List<JobApplicationResponse>>> applicationsForJob(@PathVariable Long jobId) {
        return ok("Applications fetched", jobService.listApplicationsForJob(jobId));
    }

    @PatchMapping("/admin/jobs/applications/{applicationId}/status")
    public ResponseEntity<ApiResponseDto<JobApplicationResponse>> updateApplicationStatus(
            @PathVariable Long applicationId,
            @Valid @RequestBody UpdateApplicationStatusRequest req
    ) {
        return ok("Application status updated", jobService.updateApplicationStatus(applicationId, req.status()));
    }

    @PostMapping("/admin/jobs/applications/{applicationId}/interview-mail")
    public ResponseEntity<ApiResponseDto<JobApplicationResponse>> sendInterviewMail(
            @PathVariable Long applicationId,
            @Valid @RequestBody SendInterviewMailRequest req
    ) {
        return ok("Interview email sent successfully", jobService.sendInterviewMail(applicationId, req));
    }

    private String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "admin";
    }

    private Long optionalCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return null;
        }
        return userRepository.findByEmail(auth.getName())
                .or(() -> userRepository.findByMobile(auth.getName()))
                .map(User::getId)
                .orElse(null);
    }

    private Long requiredCurrentUserId() {
        Long id = optionalCurrentUserId();
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please login to apply for jobs");
        }
        return id;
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