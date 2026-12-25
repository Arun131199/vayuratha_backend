package com.vayurathaEcom.vayuecom.service.jobs;

import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.JobRequestResponse;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobRequest;
import com.vayurathaEcom.vayuecom.enums.jobs.JobRequestStatus;
import com.vayurathaEcom.vayuecom.repository.jobs.JobRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/** "Can't find your job?" in the app's Jobs page; the team follows up from Jobs > Job Requests in the dashboard. */
@Service
@RequiredArgsConstructor
public class JobRequestService {

    static final int MAX_WAITING = 3;
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private final JobRequestRepository requests;
    private final GcsResumeStorageService resumes;

    @Transactional
    public JobRequestResponse create(Long userId, String jobWanted, String name, String email, String mobile,
                                     String message, MultipartFile resume) {
        String job = text(jobWanted, "The job you want", 150);
        String cleanName = text(name, "Name", 150);
        String cleanEmail = text(email, "Email", 150);
        if (!EMAIL.matcher(cleanEmail).matches()) throw bad("Please enter a valid email address");
        String cleanMobile = text(mobile, "Mobile number", 30);
        int digits = cleanMobile.replaceAll("\\D", "").length();
        if (digits < 10 || digits > 15) throw bad("Please enter a valid mobile number");
        String cleanMessage = text(message, "Message", 2000);
        JobService.validatePdfResume(resume);

        if (requests.countByUserIdAndStatus(userId, JobRequestStatus.NEW) >= MAX_WAITING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You already have " + MAX_WAITING + " job requests waiting. Our team will contact you soon");
        }

        String objectName = "resumes/job_requests/user_" + userId + "/" + UUID.randomUUID() + ".pdf";
        resumes.uploadPdfResume(objectName, resume);
        return toResponse(requests.save(JobRequest.builder()
                .userId(userId).jobWanted(job).name(cleanName).email(cleanEmail).mobile(cleanMobile).message(cleanMessage)
                .resumeOriginalName(JobService.sanitizeFilename(resume.getOriginalFilename()))
                .resumeObjectName(objectName)
                .build()));
    }

    @Transactional(readOnly = true)
    public List<JobRequestResponse> list() {
        return requests.findAllByOrderByCreatedAtDesc().stream().map(JobRequestService::toResponse).toList();
    }

    @Transactional
    public JobRequestResponse updateStatus(Long id, JobRequestStatus status) {
        JobRequest request = load(id);
        request.setStatus(status);
        return toResponse(requests.save(request));
    }

    /** Made when the resume is opened: the link works for 15 minutes only. */
    @Transactional(readOnly = true)
    public String resumeUrl(Long id) {
        return resumes.generateSignedViewUrl(load(id).getResumeObjectName());
    }

    private JobRequest load(Long id) {
        return requests.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job request not found"));
    }

    private static String text(String value, String label, int max) {
        String clean = value == null ? "" : value.trim();
        if (clean.isEmpty()) throw bad(label + " is required");
        if (clean.length() > max) throw bad(label + " must be " + max + " characters or less");
        return clean;
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static JobRequestResponse toResponse(JobRequest r) {
        return new JobRequestResponse(r.getId(), r.getJobWanted(), r.getName(), r.getEmail(), r.getMobile(),
                r.getMessage(), r.getResumeOriginalName(), r.getStatus(), r.getCreatedAt());
    }
}
