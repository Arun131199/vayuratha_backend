package com.vayurathaEcom.vayuecom.DTO.jobs;

import com.vayurathaEcom.vayuecom.enitity.jobs.JobApplication;
import com.vayurathaEcom.vayuecom.enums.jobs.ApplicationStatus;
import com.vayurathaEcom.vayuecom.enums.jobs.EmploymentType;
import com.vayurathaEcom.vayuecom.enums.jobs.JobStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class JobDtos {
    private JobDtos() {
    }

    public record CreateJobRequest(
            @NotBlank @Size(max = 180) String title,
            @Size(max = 120) String department,
            @NotBlank @Size(max = 150) String location,
            @Size(max = 60) String workMode,
            EmploymentType employmentType,
            @Size(max = 80) String experienceRequired,
            @Size(max = 120) String salaryRange,
            @NotBlank String description,
            String requirements,
            LocalDate applicationDeadline,
            Long categoryId,
            // step 2 test (a test marked "job test"); null = no test
            Long jobTestId
    ) {
    }

    /** testId null: no test for this job */
    public record UpdateJobTestRequest(Long testId) {}

    public record UpdateJobStatusRequest(
            JobStatus status
    ) {
    }

    /** A job request from the app. The resume itself is opened through a separate short-lived link. */
    public record JobRequestResponse(
            Long id,
            String jobWanted,
            String name,
            String email,
            String mobile,
            String message,
            String resumeName,
            com.vayurathaEcom.vayuecom.enums.jobs.JobRequestStatus status,
            LocalDateTime createdAt
    ) {
    }

    public record UpdateJobRequestStatus(
            @NotNull com.vayurathaEcom.vayuecom.enums.jobs.JobRequestStatus status
    ) {
    }

    public record UpdateApplicationStatusRequest(
            ApplicationStatus status
    ) {
    }

    public record JobPostingResponse(
            Long id,
            String title,
            String department,
            String location,
            String workMode,
            EmploymentType employmentType,
            String experienceRequired,
            String salaryRange,
            String description,
            String requirements,
            LocalDate applicationDeadline,
            JobStatus status,
            String postedBy,
            LocalDateTime createdAt,
            long applicantCount,
            boolean alreadyApplied,
            Long categoryId,
            String categoryName,
            Long jobTestId,
            String jobTestTitle,
            /** The last date to apply is over. Moving the date forward makes it false again. */
            boolean finished
    ) {
    }

    /** For the website: no login needed, so no staff name or applicant count. */
    public record PublicJobResponse(
            Long id,
            String title,
            String department,
            String location,
            String workMode,
            EmploymentType employmentType,
            String experienceRequired,
            String salaryRange,
            String description,
            String requirements,
            LocalDate applicationDeadline,
            String categoryName
    ) {
    }

    public record JobCategoryRequest(
            @NotBlank(message = "Category name is required") @Size(max = 120) String name,
            @Size(max = 300) String description,
            @Size(max = 60) String icon,
            Boolean active
    ) {
    }

    /** categoryId null = remove the job from its category. */
    public record UpdateJobCategoryRequest(Long categoryId) {
    }

    public record JobCategoryResponse(
            Long id,
            String name,
            String description,
            String icon,
            Integer displayOrder,
            Boolean active,
            long openJobCount
    ) {
    }

    public record JobApplicationResponse(
            Long id,
            Long jobId,
            String jobTitle,
            Long userId,
            String applicantName,
            String applicantEmail,
            String applicantMobile,
            JobApplication.Gender applicantGender,
            String portfolioUrl,
            String coverNote,
            String resumeOriginalName,
            String resumeViewUrl,
            long resumeSizeBytes,
            ApplicationStatus status,
            LocalDateTime appliedAt,
            // ---- hiring steps ----
            com.vayurathaEcom.vayuecom.enums.jobs.StageResult onlineInterview,
            com.vayurathaEcom.vayuecom.enums.jobs.StageResult test,
            com.vayurathaEcom.vayuecom.enums.jobs.StageResult inPerson,
            /** 1 = online interview, 2 = test, 3 = in-person interview, 4 = hired; 0 = not selected */
            int currentStep,
            /** the job has a test and the candidate can start or continue it now */
            boolean testAvailable,
            /** NOT_STARTED | IN_PROGRESS | SUBMITTED */
            String testStatus,
            Integer testScore,
            Integer testTotal,
            Double testPercentage,
            java.time.Instant testSubmittedAt,
            LocalDateTime interviewMailSentAt,
            LocalDateTime selectionMailSentAt
    ) {
    }

    /** Dashboard: pass or fail one step. stage = ONLINE_INTERVIEW | TEST | IN_PERSON, result = PASSED | FAILED | PENDING */
    public record UpdateStageRequest(
            @jakarta.validation.constraints.NotBlank String stage,
            @jakarta.validation.constraints.NotBlank String result
    ) {
    }

    /** Tests that can be linked to a job (marked "job test" in the Tests module). */
    public record JobTestOption(
            Long id,
            String title,
            Integer questionCount,
            long uploadedQuestions,
            Integer durationMinutes
    ) {
    }

    public record JobTestSubmitted(
            Long applicationId,
            String message
    ) {
    }

    public record SendInterviewMailRequest(
            @jakarta.validation.constraints.NotBlank String templateType, // SHORTLIST_INTERVIEW | TECHNICAL_ROUND | HR_INTERVIEW | SELECTED
            // for SELECTED these are the joining date, reporting time, work location and joining details
            @jakarta.validation.constraints.NotNull java.time.LocalDate interviewDate,
            @jakarta.validation.constraints.NotBlank String interviewTime,
            String interviewMode,
            String interviewDetails,
            String extraNotes
    ) {
    }
}
