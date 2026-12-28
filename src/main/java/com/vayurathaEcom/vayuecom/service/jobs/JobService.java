package com.vayurathaEcom.vayuecom.service.jobs;

import com.vayurathaEcom.vayuecom.enums.jobs.InterviewEmailTemplate;

import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.*;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobApplication;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobCategory;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobPosting;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobTestAttempt;
import com.vayurathaEcom.vayuecom.enitity.MobileTest;
import com.vayurathaEcom.vayuecom.enums.jobs.HiringStage;
import com.vayurathaEcom.vayuecom.enums.jobs.StageResult;
import com.vayurathaEcom.vayuecom.repository.jobs.JobTestAttemptRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestQuestionRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestRepository;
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
import java.time.ZoneId;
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
    private final JobTestAttemptRepository jobTestAttempts;
    private final MobileTestRepository mobileTests;
    private final MobileTestQuestionRepository mobileTestQuestions;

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
        return jobPostingRepository.findByStatusOrderByCreatedAtDesc(JobStatus.OPEN).stream()
                .filter(job -> !Boolean.TRUE.equals(job.getArchived()))
                .filter(job -> job.getCategory() == null || Boolean.TRUE.equals(job.getCategory().getActive()))
                .filter(job -> !isFinished(job))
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
                .jobTestId(validJobTestIdOrNull(req.jobTestId()))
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
        job.setJobTestId(validJobTestIdOrNull(req.jobTestId()));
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

    /** Step 2 test for everyone who applied to this job. */
    @Transactional
    public JobPostingResponse updateJobTest(Long jobId, Long testId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        job.setJobTestId(validJobTestIdOrNull(testId));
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

        if (isFinished(job)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The last date to apply for this job is over");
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

        sendApplicationReceivedMail(saved, job.getTitle());
        return toApplicationResponse(saved, job, null);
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
        List<JobApplication> apps = jobApplicationRepository.findByJobIdOrderByAppliedAtDesc(jobId);
        Map<Long, JobTestAttempt> attempts = attemptsFor(apps);
        return apps.stream()
                .map(app -> toApplicationResponse(app, job, attempts.get(app.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> listMyApplications(Long userId) {
        Map<Long, JobPosting> jobs = new HashMap<>();
        for (JobPosting p : jobPostingRepository.findAll()) {
            jobs.put(p.getId(), p);
        }
        List<JobApplication> apps = jobApplicationRepository.findByUserIdOrderByAppliedAtDesc(userId);
        Map<Long, JobTestAttempt> attempts = attemptsFor(apps);
        return apps.stream()
                .map(app -> toApplicationResponse(app, jobs.get(app.getJobId()), attempts.get(app.getId())))
                .toList();
    }

    @Transactional
    public JobApplicationResponse updateApplicationStatus(Long applicationId, ApplicationStatus status) {
        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
        app.setStatus(status);
        JobApplication saved = jobApplicationRepository.save(app);
        return toApplicationResponse(saved, jobPostingRepository.findById(app.getJobId()).orElse(null),
                jobTestAttempts.findByApplicationId(saved.getId()).orElse(null));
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

        InterviewEmailTemplate template = parseEnum(InterviewEmailTemplate.class, req.templateType(), "mail type");
        if (template == InterviewEmailTemplate.SELECTED) {
            return sendSelectionMail(app, jobTitle, req);
        }
        if (app.getStatus() == ApplicationStatus.HIRED || app.getStatus() == ApplicationStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This applicant is already " + app.getStatus().name().toLowerCase() + ". Interview mails are for applicants still in the steps.");
        }

        // an interview mail moves a new applicant forward, never an applicant back
        if (app.getStatus() == ApplicationStatus.APPLIED) {
            app.setStatus(ApplicationStatus.SHORTLISTED);
        }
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

        return toApplicationResponse(saved, jobPostingRepository.findById(saved.getJobId()).orElse(null),
                jobTestAttempts.findByApplicationId(saved.getId()).orElse(null));
    }

    /** "You are selected" mail, only after the in-person interview (step 3) is passed. Status stays HIRED. */
    private JobApplicationResponse sendSelectionMail(JobApplication app, String jobTitle, SendInterviewMailRequest req) {
        if (app.getInPersonResult() != StageResult.PASSED || app.getStatus() != ApplicationStatus.HIRED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Send the selection mail after the applicant passes all 3 steps");
        }
        String body = EmailTemplates.jobSelected(
                app.getApplicantName(),
                jobTitle,
                req.interviewDate().toString(),
                req.interviewTime().trim(),
                trimOrNull(req.interviewMode()),
                trimOrNull(req.interviewDetails()),
                req.extraNotes()
        );
        emailService.sendEmail(app.getApplicantEmail(), "Congratulations! You are selected for " + jobTitle + " — Vayuratha", body);
        app.setSelectionMailSentAt(LocalDateTime.now());
        JobApplication saved = jobApplicationRepository.save(app);
        return toApplicationResponse(saved, jobPostingRepository.findById(saved.getJobId()).orElse(null),
                jobTestAttempts.findByApplicationId(saved.getId()).orElse(null));
    }

    static void validatePdfResume(MultipartFile file) {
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

    static String sanitizeFilename(String name) {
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

    /** Last date to apply is over, by Indian date (the server clock is UTC). The last date itself still counts. */
    static boolean isFinished(JobPosting job) {
        return job.getApplicationDeadline() != null
                && LocalDate.now(ZoneId.of("Asia/Kolkata")).isAfter(job.getApplicationDeadline());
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
                job.getCategory() != null ? job.getCategory().getName() : null,
                job.getJobTestId(),
                job.getJobTestId() == null ? null : mobileTests.findById(job.getJobTestId()).map(MobileTest::getTitle).orElse(null),
                isFinished(job)
        );
    }

    private JobApplicationResponse toApplicationResponse(JobApplication app, JobPosting job, JobTestAttempt attempt) {
        StageResult online = orPending(app.getOnlineInterviewResult());
        StageResult test = orPending(app.getTestResult());
        StageResult inPerson = orPending(app.getInPersonResult());
        int step;
        if (online == StageResult.FAILED || test == StageResult.FAILED || inPerson == StageResult.FAILED) step = 0;
        else if (online != StageResult.PASSED) step = 1;
        else if (test != StageResult.PASSED) step = 2;
        else if (inPerson != StageResult.PASSED) step = 3;
        else step = 4;

        String testStatus = attempt == null ? "NOT_STARTED" : attempt.getStatus().name();
        boolean testAvailable = step == 2
                && job != null && job.getJobTestId() != null
                && (attempt == null || attempt.getStatus() == JobTestAttempt.Status.IN_PROGRESS);

        return new JobApplicationResponse(
                app.getId(),
                app.getJobId(),
                job != null ? job.getTitle() : "Job",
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
                app.getAppliedAt(),
                online,
                test,
                inPerson,
                step,
                testAvailable,
                testStatus,
                attempt != null ? attempt.getScore() : null,
                attempt != null ? attempt.getTotalQuestions() : null,
                attempt != null ? attempt.getPercentage() : null,
                attempt != null ? attempt.getSubmittedAt() : null,
                app.getInterviewerMailSendAt(),
                app.getSelectionMailSentAt()
        );
    }

    private static StageResult orPending(StageResult r) {
        return r == null ? StageResult.PENDING : r;
    }

    private Map<Long, JobTestAttempt> attemptsFor(List<JobApplication> apps) {
        if (apps.isEmpty()) return Map.of();
        Map<Long, JobTestAttempt> map = new HashMap<>();
        for (JobTestAttempt a : jobTestAttempts.findByApplicationIdIn(apps.stream().map(JobApplication::getId).toList())) {
            map.put(a.getApplicationId(), a);
        }
        return map;
    }

    private Long validJobTestIdOrNull(Long testId) {
        if (testId == null) return null;
        MobileTest t = mobileTests.findById(testId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected test was not found"));
        if (!Boolean.TRUE.equals(t.getJobTest()) || Boolean.TRUE.equals(t.getIsArchived())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Pick a test marked \"Job test\" in the Tests module");
        }
        return testId;
    }

    /** Tests the dashboard can link to a job. */
    @Transactional(readOnly = true)
    public List<JobTestOption> listJobTests() {
        return mobileTests.findAll().stream()
                .filter(t -> Boolean.TRUE.equals(t.getJobTest()) && !Boolean.TRUE.equals(t.getIsArchived()))
                .sorted(Comparator.comparing(MobileTest::getId).reversed())
                .map(t -> new JobTestOption(t.getId(), t.getTitle(), t.getQuestionCount(),
                        mobileTestQuestions.countByTestId(t.getId()), t.getDurationMinutes()))
                .toList();
    }

    /**
     * Dashboard: pass or fail one step. Steps go in order, so a step can be decided only once the one
     * before it is passed. The overall status follows: a fail rejects, the online interview shortlists,
     * the in-person interview hires.
     */
    @Transactional
    public JobApplicationResponse updateStage(Long applicationId, UpdateStageRequest req) {
        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
        HiringStage stage = parseEnum(HiringStage.class, req.stage(), "stage");
        StageResult result = parseEnum(StageResult.class, req.result(), "result");

        StageResult online = orPending(app.getOnlineInterviewResult());
        StageResult test = orPending(app.getTestResult());
        switch (stage) {
            case ONLINE_INTERVIEW -> {
                if (result != StageResult.PASSED) {
                    // un-passing the first step closes the later ones again
                    app.setTestResult(null);
                    app.setInPersonResult(null);
                }
                app.setOnlineInterviewResult(result);
            }
            case TEST -> {
                if (online != StageResult.PASSED) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Pass the online interview first");
                }
                if (result != StageResult.PASSED) app.setInPersonResult(null);
                app.setTestResult(result);
            }
            case IN_PERSON -> {
                if (online != StageResult.PASSED || test != StageResult.PASSED) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Pass the online interview and the test first");
                }
                app.setInPersonResult(result);
            }
        }

        StageResult o = orPending(app.getOnlineInterviewResult());
        StageResult t = orPending(app.getTestResult());
        StageResult p = orPending(app.getInPersonResult());
        if (o == StageResult.FAILED || t == StageResult.FAILED || p == StageResult.FAILED) {
            app.setStatus(ApplicationStatus.REJECTED);
        } else if (p == StageResult.PASSED) {
            app.setStatus(ApplicationStatus.HIRED);
        } else if (o == StageResult.PASSED) {
            app.setStatus(ApplicationStatus.SHORTLISTED);
        } else {
            app.setStatus(ApplicationStatus.APPLIED);
        }
        app.setStageUpdatedAt(LocalDateTime.now());
        JobApplication saved = jobApplicationRepository.save(app);
        return toApplicationResponse(saved, jobPostingRepository.findById(saved.getJobId()).orElse(null),
                jobTestAttempts.findByApplicationId(saved.getId()).orElse(null));
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String raw, String field) {
        try {
            return Enum.valueOf(type, raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + field + ": " + raw);
        }
    }

    /** "We got your application" mail; a mail failure never stops the application. */
    private void sendApplicationReceivedMail(JobApplication app, String jobTitle) {
        try {
            emailService.sendEmail(app.getApplicantEmail(),
                    "Application received: " + jobTitle + " — Vayuratha",
                    EmailTemplates.jobApplicationReceived(app.getApplicantName(), jobTitle));
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(JobService.class)
                    .warn("Could not send application mail for application {}: {}", app.getId(), e.getMessage());
        }
    }
}