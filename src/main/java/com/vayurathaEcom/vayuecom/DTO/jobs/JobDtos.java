package com.vayurathaEcom.vayuecom.DTO.jobs;

import com.vayurathaEcom.vayuecom.enitity.jobs.JobApplication;
import com.vayurathaEcom.vayuecom.enums.jobs.ApplicationStatus;
import com.vayurathaEcom.vayuecom.enums.jobs.EmploymentType;
import com.vayurathaEcom.vayuecom.enums.jobs.JobStatus;
import jakarta.validation.constraints.NotBlank;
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
            Long categoryId
    ) {
    }

    public record UpdateJobStatusRequest(
            JobStatus status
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
            String categoryName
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
            LocalDateTime appliedAt
    ) {
    }

    public record SendInterviewMailRequest(
            @jakarta.validation.constraints.NotBlank String templateType, // SHORTLIST_INTERVIEW | TECHNICAL_ROUND | HR_INTERVIEW
            @jakarta.validation.constraints.NotNull java.time.LocalDate interviewDate,
            @jakarta.validation.constraints.NotBlank String interviewTime,
            String interviewMode,
            String interviewDetails,
            String extraNotes
    ) {
    }
}
