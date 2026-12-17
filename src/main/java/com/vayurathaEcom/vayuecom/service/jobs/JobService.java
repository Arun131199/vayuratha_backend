package com.vayurathaEcom.vayuecom.service.jobs;

import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.*;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobApplication;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobCategory;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobPosting;
import com.vayurathaEcom.vayuecom.enums.jobs.ApplicationStatus;
import com.vayurathaEcom.vayuecom.enums.jobs.EmploymentType;
import com.vayurathaEcom.vayuecom.enums.jobs.JobStatus;
import com.vayurathaEcom.vayuecom.repository.jobs.JobApplicationRepository;
import com.vayurathaEcom.vayuecom.repository.jobs.JobCategoryRepository;
import com.vayurathaEcom.vayuecom.repository.jobs.JobPostingRepository;
import com.vayurathaEcom.vayuecom.service.EmailService;
import com.vayurathaEcom.vayuecom.util.EmailTemplates;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class JobService {

    private static final long MAX_PDF_BYTES = 5L * 1024 * 1024; // 5 MB

    private final JobPostingRepository jobPostingRepository;
    private final JobCategoryRepository jobCategoryRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final GcsResumeStorageService gcsResumeStorageService;
    private final EmailService emailService;

    @Transactional(readOnly = true)
    public List<JobPostingResponse> listOpenJobs(Long currentUserId) {
        return jobPostingRepository.findByStatusOrderByCreatedAtDesc(JobStatus.OPEN).stream()
                .filter(job -> !Boolean.TRUE.equals(job.getArchived()))
                .filter(job -> job.getCategory() == null || Boolean.TRUE.equals(job.getCategory().getActive()))
                .map(job -> toJobResponse(job, currentUserId))
                .toList();
    }

    /** Website job page: open jobs that still accept applications. */
    @Transactional(readOnly = true)
    public List<PublicJobResponse> listPublicJobs() {
        LocalDate today = LocalDate.now();
        return jobPostingRepository.findByStatusOrderByCreatedAtDesc(JobStatus.OPEN).stream()
                .filter(job -> !Boolean.TRUE.equals(job.getArchived()))
                .filter(job -> job.getCategory() == null || Boolean.TRUE.equals(job.getCategory().getActive()))
                .filter(job -> job.getApplicationDeadline() == null || !today.isAfter(job.getApplicationDeadline()))
                .map(job -> new PublicJobResponse(
                        job.getId(),
                        job.getTitle(),
                        trimOrNull(job.getDepartment()),
                        job.getLocation(),
                        job.getWorkMode(),
                        job.getEmploymentType(),
                        job.getExperienceRequired(),
                        job.getSalaryRange(),
                        job.getDescription(),
                        job.getRequirements(),
                        job.getApplicationDeadline(),
                        job.getCategory() != null ? job.getCategory().getName() : null
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<JobPostingResponse> listAllJobsForAdmin() {
        return jobPostingRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(job -> !Boolean.TRUE.equals(job.getArchived()))
                .map(job -> toJobResponse(job, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<JobPostingResponse> listArchivedJobsForAdmin() {
        return jobPostingRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(job -> Boolean.TRUE.equals(job.getArchived()))
                .map(job -> toJobResponse(job, null))
                .toList();
    }

    @Transactional
    public JobPostingResponse archiveJob(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        job.setArchived(true);
        job.setStatus(JobStatus.CLOSED); // archived jobs stop taking applications
        return toJobResponse(jobPostingRepository.save(job), null);
    }

    @Transactional
    public JobPostingResponse restoreJob(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        job.setArchived(false); // stays CLOSED until an admin reopens it
        return toJobResponse(jobPostingRepository.save(job), null);
    }

    @Transactional
    public JobPostingResponse createJob(CreateJobRequest req, String postedBy) {
        JobPosting job = JobPosting.builder()
                .title(req.title().trim())
                .department(trimOrEmpty(req.department()))
                .location(req.location().trim())
                .workMode(req.workMode() != null && !req.workMode().isBlank() ? req.workMode().trim() : "On-site")
                .employmentType(req.employmentType() != null ? req.employmentType() : EmploymentType.FULL_TIME)
                .experienceRequired(trimOrNull(req.experienceRequired()))
                .salaryRange(trimOrNull(req.salaryRange()))
                .description(req.description().trim())
                .requirements(trimOrNull(req.requirements()))
                .applicationDeadline(req.applicationDeadline())
                .status(JobStatus.OPEN)
                .postedBy(postedBy)
                .category(findCategoryOrNull(req.categoryId()))
                .build();

        return toJobResponse(jobPostingRepository.save(job), null);
    }

    @Transactional
    public JobPostingResponse updateJob(Long jobId, CreateJobRequest req) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        job.setTitle(req.title().trim());
        job.setDepartment(trimOrEmpty(req.department()));
        job.setLocation(req.location().trim());
        if (trimOrNull(req.workMode()) != null) job.setWorkMode(req.workMode().trim());
        if (req.employmentType() != null) job.setEmploymentType(req.employmentType());
        job.setExperienceRequired(trimOrNull(req.experienceRequired()));
        job.setSalaryRange(trimOrNull(req.salaryRange()));
        job.setDescription(req.description().trim());
        job.setRequirements(trimOrNull(req.requirements()));
        job.setApplicationDeadline(req.applicationDeadline());
        job.setCategory(findCategoryOrNull(req.categoryId()));
        return toJobResponse(jobPostingRepository.save(job), null);
    }

    @Transactional
    public JobPostingResponse updateJobStatus(Long jobId, JobStatus status) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        job.setStatus(status);
        return toJobResponse(jobPostingRepository.save(job), null);
    }

    @Transactional
    public JobPostingResponse updateJobCategory(Long jobId, Long categoryId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        job.setCategory(findCategoryOrNull(categoryId));
        return toJobResponse(jobPostingRepository.save(job), null);
    }

    private JobCategory findCategoryOrNull(Long categoryId) {
        if (categoryId == null) return null;
        return jobCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Job category not found"));
    }

    @Transactional
    public void deleteJob(Long jobId) {
        if (!jobPostingRepository.existsById(jobId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found");
        }
        jobPostingRepository.deleteById(jobId);
    }

    @Transactional
    public JobApplicationResponse applyForJob(
            Long jobId,
            Long userId,
            MultipartFile resumePdf,
            String name,
            String email,
            String mobileNumber,
            String genderRaw,
            String portfolioUrl,
            String coverNote
    ) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));

        if (job.getStatus() != JobStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Applications for this job are closed");
        }

        if (job.getApplicationDeadline() != null && LocalDate.now().isAfter(job.getApplicationDeadline())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Application deadline has passed");
        }

        if (jobApplicationRepository.existsByJobIdAndUserId(jobId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied for this job");
        }

        String cleanName = trimOrNull(name);
        String cleanEmail = trimOrNull(email);
        String cleanMobile = trimOrNull(mobileNumber);

        if (cleanName == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
        }
        if (cleanEmail == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        if (cleanMobile == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mobile number is required");
        }

        JobApplication.Gender gender = parseGender(genderRaw);
        validatePdfResume(resumePdf);

        String originalName = sanitizeFilename(resumePdf.getOriginalFilename());
        String objectName = "resumes/job_" + jobId + "/user_" + userId + "/" + UUID.randomUUID() + ".pdf";

        gcsResumeStorageService.uploadPdfResume(objectName, resumePdf);

        JobApplication saved = jobApplicationRepository.save(
                JobApplication.builder()
                        .jobId(jobId)
                        .userId(userId)
                        .applicantName(cleanName)
                        .applicantEmail(cleanEmail)
                        .applicantMobile(cleanMobile)
                        .applicantGender(gender)
                        .portfolioUrl(trimOrNull(portfolioUrl))
                        .coverNote(trimOrNull(coverNote))
                        .resumeOriginalName(originalName)
                        .resumeObjectName(objectName)
                        .resumeSizeBytes(resumePdf.getSize())
                        .status(ApplicationStatus.APPLIED)
                        .build()
        );

        return toApplicationResponse(saved, job.getTitle());
    }

    private JobApplication.Gender parseGender(String genderRaw) {
        if (genderRaw == null || genderRaw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Gender is required");
        }
        try {
            return JobApplication.Gender.valueOf(genderRaw.trim().toUpperCase().replace(" ", "_"));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid gender value");
        }
    }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> listApplicationsForJob(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        return jobApplicationRepository.findByJobIdOrderByAppliedAtDesc(jobId).stream()
                .map(app -> toApplicationResponse(app, job.getTitle()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> listMyApplications(Long userId) {
        Map<Long, String> jobTitleMap = new HashMap<>();
        for (JobPosting p : jobPostingRepository.findAll()) {
            jobTitleMap.put(p.getId(), p.getTitle());
        }
        return jobApplicationRepository.findByUserIdOrderByAppliedAtDesc(userId).stream()
                .map(app -> toApplicationResponse(app, jobTitleMap.getOrDefault(app.getJobId(), "Job")))
                .toList();
    }

    @Transactional
    public JobApplicationResponse updateApplicationStatus(Long applicationId, ApplicationStatus status) {
        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
        app.setStatus(status);
        String jobTitle = jobPostingRepository.findById(app.getJobId())
                .map(JobPosting::getTitle)
                .orElse("Job");
        return toApplicationResponse(jobApplicationRepository.save(app), jobTitle);
    }

    @Transactional
    public JobApplicationResponse sendInterviewMail(Long applicationId, SendInterviewMailRequest req) {
        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));

        if (app.getApplicantEmail() == null || app.getApplicantEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Applicant email is missing");
        }

        String jobTitle = jobPostingRepository.findById(app.getJobId())
                .map(JobPosting::getTitle)
                .orElse("Open Position");

        app.setStatus(ApplicationStatus.SHORTLISTED);
        app.setInterviewDate(req.interviewDate());
        app.setInterviewTime(req.interviewTime().trim());
        app.setInterviewMode(trimOrNull(req.interviewMode()));
        app.setInterviewDetails(trimOrNull(req.interviewDetails()));
        app.setInterviewerMailSendAt(LocalDateTime.now());

        JobApplication saved = jobApplicationRepository.save(app);

        String subject = switch (req.templateType() == null ? "" : req.templateType().toUpperCase()) {
            case "TECHNICAL_ROUND" -> "Technical Interview Scheduled: " + jobTitle + " — Vayuratha";
            case "HR_INTERVIEW" -> "HR Interview Scheduled: " + jobTitle + " — Vayuratha";
            default -> "Shortlisted! Next Round Interview for " + jobTitle + " — Vayuratha";
        };

        String body = EmailTemplates.jobShortlistedInterview(
                saved.getApplicantName(),
                jobTitle,
                req.templateType(),
                req.interviewDate().toString(),
                saved.getInterviewTime(),
                saved.getInterviewMode(),
                saved.getInterviewDetails(),
                req.extraNotes()
        );

        emailService.sendEmail(saved.getApplicantEmail(), subject, body);

        return toApplicationResponse(saved, jobTitle);
    }

    private void validatePdfResume(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resume PDF is required");
        }
        if (file.getSize() > MAX_PDF_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resume PDF must be 5 MB or smaller");
        }

        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

        boolean hasPdfExtension = filename.endsWith(".pdf");
        boolean hasPdfMime = "application/pdf".equals(contentType) || "application/x-pdf".equals(contentType);

        if (!hasPdfExtension || !hasPdfMime) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF files (.pdf) are allowed for resume");
        }

        try (InputStream is = file.getInputStream()) {
            byte[] header = is.readNBytes(5);
            String signature = new String(header, StandardCharsets.US_ASCII);
            if (!signature.startsWith("%PDF-")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid PDF file content");
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not validate uploaded file");
        }
    }

    private String sanitizeFilename(String name) {
        if (name == null || name.isBlank()) return "resume.pdf";
        String clean = Paths.get(name).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
        return clean.toLowerCase().endsWith(".pdf") ? clean : clean + ".pdf";
    }

    private String trimOrNull(String val) {
        if (val == null) return null;
        String t = val.trim();
        return t.isEmpty() ? null : t;
    }

    /** The department column does not allow null, but the field is optional for admins. */
    private String trimOrEmpty(String val) {
        return val == null ? "" : val.trim();
    }

    private JobPostingResponse toJobResponse(JobPosting job, Long currentUserId) {
        long count = jobApplicationRepository.countByJobId(job.getId());
        boolean applied = currentUserId != null && jobApplicationRepository.existsByJobIdAndUserId(job.getId(), currentUserId);
        return new JobPostingResponse(
                job.getId(),
                job.getTitle(),
                trimOrNull(job.getDepartment()),
                job.getLocation(),
                job.getWorkMode(),
                job.getEmploymentType(),
                job.getExperienceRequired(),
                job.getSalaryRange(),
                job.getDescription(),
                job.getRequirements(),
                job.getApplicationDeadline(),
                job.getStatus(),
                job.getPostedBy(),
                job.getCreatedAt(),
                count,
                applied,
                job.getCategory() != null ? job.getCategory().getId() : null,
                job.getCategory() != null ? job.getCategory().getName() : null
        );
    }

    private JobApplicationResponse toApplicationResponse(JobApplication app, String jobTitle) {
        return new JobApplicationResponse(
                app.getId(),
                app.getJobId(),
                jobTitle,
                app.getUserId(),
                app.getApplicantName(),
                app.getApplicantEmail(),
                app.getApplicantMobile(),
                app.getApplicantGender(),
                app.getPortfolioUrl(),
                app.getCoverNote(),
                app.getResumeOriginalName(),
                gcsResumeStorageService.generateSignedViewUrl(app.getResumeObjectName()),
                app.getResumeSizeBytes(),
                app.getStatus(),
                app.getAppliedAt()
        );
    }
}