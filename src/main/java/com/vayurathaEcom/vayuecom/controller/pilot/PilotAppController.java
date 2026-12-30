package com.vayurathaEcom.vayuecom.controller.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotDocumentType;
import com.vayurathaEcom.vayuecom.service.pilot.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static com.vayurathaEcom.vayuecom.controller.pilot.PilotController.ok;

@RestController
@RequestMapping("/api/v1/pilots")
@RequiredArgsConstructor
public class PilotAppController {

    private final CurrentPilot currentPilot;
    private final com.vayurathaEcom.vayuecom.service.pilot.PilotAccountService accountService;
    private final PilotAppService appService;
    private final PilotJobService jobService;
    private final JobReviewService reviewService;
    private final PilotDroneService droneService;
    private final PilotJobPhotoService photoService;
    private final PilotAvailabilityService availabilityService;
    private final PilotStatementService statementService;
    private final PilotAppErrorService appErrorService;

    /** Turn on when no pilot uses the first app version any more: it cannot send photos or the checklist. */
    @org.springframework.beans.factory.annotation.Value("${pilot.work-proof.all-versions:false}")
    private boolean allVersions;

    /** App versions with photos, the checklist and the arrival check send this header. */
    private boolean needsProof(HttpServletRequest r) {
        String version = r.getHeader("X-Pilot-App");
        return allVersions || (version != null && version.matches("[2-9]|[1-9]\\d{1,3}"));
    }

    @GetMapping("/services")
    public ResponseEntity<ApiResponseDto<List<ServiceOption>>> services() {
        return ok("Services", appService.serviceOptions());
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponseDto<PilotMe>> me(HttpServletRequest r) {
        return ok("Profile", appService.me(currentPilot.id(r)));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponseDto<java.time.LocalDateTime>> deleteAccount(HttpServletRequest r) {
        return ok("Your account is closed and will be deleted", accountService.requestDeletion(currentPilot.id(r)));
    }

    @PatchMapping("/me/profile")
    public ResponseEntity<ApiResponseDto<PilotMe>> profile(HttpServletRequest r, @RequestBody ProfileUpdateRequest body) {
        return ok("Profile updated", appService.updateProfile(currentPilot.id(r), body));
    }

    @PostMapping("/me/email")
    public ResponseEntity<ApiResponseDto<PilotMe>> email(HttpServletRequest r, @RequestBody EmailRequest body) {
        return ok("Verification link sent", appService.sendEmailVerification(currentPilot.id(r), body.email()));
    }

    @PutMapping("/me/specialities")
    public ResponseEntity<ApiResponseDto<PilotMe>> specialities(HttpServletRequest r, @RequestBody SpecialitiesRequest body) {
        return ok("Services saved", appService.updateSpecialities(currentPilot.id(r), body.serviceIds()));
    }

    @PatchMapping("/me/location")
    public ResponseEntity<ApiResponseDto<PilotMe>> location(HttpServletRequest r, @RequestBody LocationRequest body) {
        return ok("Location updated", appService.updateLocation(currentPilot.id(r), body));
    }

    @GetMapping("/me/documents")
    public ResponseEntity<ApiResponseDto<List<DocumentItem>>> documents(HttpServletRequest r) {
        return ok("Documents", appService.documents(currentPilot.id(r)));
    }

    @PostMapping(value = "/me/documents/{type}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<List<DocumentItem>>> upload(HttpServletRequest r,
                                                                     @PathVariable PilotDocumentType type,
                                                                     @RequestPart("file") MultipartFile file) {
        return ok("Uploaded", appService.uploadDocument(currentPilot.id(r), type, file));
    }

    @GetMapping("/me/training")
    public ResponseEntity<ApiResponseDto<TrainingOverview>> training(HttpServletRequest r) {
        return ok("Training", appService.training(currentPilot.id(r)));
    }

    @PostMapping("/me/training/book")
    public ResponseEntity<ApiResponseDto<PaymentLinkResponse>> book(HttpServletRequest r, @RequestBody BookTrainingRequest body) {
        return ok("Payment link created", appService.bookTraining(currentPilot.id(r), body.sessionId()));
    }

    @PostMapping("/me/training/payment/refresh")
    public ResponseEntity<ApiResponseDto<TrainingOverview>> refreshPayment(HttpServletRequest r) {
        return ok("Training", appService.refreshTrainingPayment(currentPilot.id(r)));
    }

    @GetMapping("/me/dashboard")
    public ResponseEntity<ApiResponseDto<Dashboard>> dashboard(HttpServletRequest r) {
        return ok("Dashboard", jobService.dashboard(currentPilot.id(r)));
    }

    @GetMapping("/me/jobs/available")
    public ResponseEntity<ApiResponseDto<List<JobCard>>> available(HttpServletRequest r) {
        return ok("Available jobs", jobService.available(currentPilot.id(r)));
    }

    /** scope = active | completed | all */
    @GetMapping("/me/jobs")
    public ResponseEntity<ApiResponseDto<List<JobCard>>> myJobs(HttpServletRequest r, @RequestParam(defaultValue = "all") String scope) {
        return ok("My jobs", jobService.myJobs(currentPilot.id(r), scope));
    }

    @GetMapping("/me/jobs/{id}")
    public ResponseEntity<ApiResponseDto<JobDetail>> job(HttpServletRequest r, @PathVariable Long id) {
        return ok("Job", jobService.detail(currentPilot.id(r), id));
    }

    @GetMapping("/me/jobs/{id}/weather")
    public ResponseEntity<ApiResponseDto<JobWeather>> weather(HttpServletRequest r, @PathVariable Long id,
                                                              @RequestParam(defaultValue = "en") String lang) {
        return ok("Weather", jobService.weather(currentPilot.id(r), id, lang));
    }

    @PostMapping("/me/jobs/{id}/accept")
    public ResponseEntity<ApiResponseDto<JobDetail>> accept(HttpServletRequest r, @PathVariable Long id) {
        return ok("Job accepted", jobService.accept(currentPilot.id(r), id));
    }

    @PostMapping("/me/jobs/{id}/decline")
    public ResponseEntity<ApiResponseDto<Void>> decline(HttpServletRequest r, @PathVariable Long id) {
        jobService.decline(currentPilot.id(r), id);
        return ok("Job declined", null);
    }

    @PostMapping("/me/jobs/{id}/cancel")
    public ResponseEntity<ApiResponseDto<Void>> cancel(HttpServletRequest r, @PathVariable Long id, @RequestBody CancelJobRequest body) {
        jobService.cancelByPilot(currentPilot.id(r), id, body);
        return ok("Job cancelled", null);
    }

    @PostMapping("/me/jobs/{id}/arrived")
    public ResponseEntity<ApiResponseDto<JobDetail>> arrived(HttpServletRequest r, @PathVariable Long id,
                                                             @RequestBody(required = false) ArrivedRequest body) {
        return ok("Marked arrived", jobService.arrived(currentPilot.id(r), id, body, needsProof(r)));
    }

    @PostMapping("/me/jobs/{id}/start")
    public ResponseEntity<ApiResponseDto<JobDetail>> start(HttpServletRequest r, @PathVariable Long id, @RequestBody StartJobRequest body) {
        return ok("Job started", jobService.start(currentPilot.id(r), id, body, needsProof(r)));
    }

    @PostMapping(value = "/me/jobs/{id}/photos/{stage}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<JobDetail>> addPhoto(HttpServletRequest r, @PathVariable Long id,
                                                              @PathVariable com.vayurathaEcom.vayuecom.enums.pilots.JobPhotoStage stage,
                                                              @RequestPart("file") MultipartFile file) {
        photoService.upload(currentPilot.id(r), id, stage, file);
        return ok("Photo added", jobService.detail(currentPilot.id(r), id));
    }

    @DeleteMapping("/me/jobs/{id}/photos/{photoId}")
    public ResponseEntity<ApiResponseDto<JobDetail>> removePhoto(HttpServletRequest r, @PathVariable Long id, @PathVariable Long photoId) {
        photoService.remove(currentPilot.id(r), id, photoId);
        return ok("Photo removed", jobService.detail(currentPilot.id(r), id));
    }

    @GetMapping("/me/availability")
    public ResponseEntity<ApiResponseDto<Availability>> availability(HttpServletRequest r) {
        return ok("Availability", availabilityService.get(currentPilot.id(r)));
    }

    @PutMapping("/me/availability")
    public ResponseEntity<ApiResponseDto<Availability>> saveAvailability(HttpServletRequest r, @RequestBody Availability body) {
        return ok("Availability saved", availabilityService.save(currentPilot.id(r), body));
    }

    @PostMapping("/me/jobs/{id}/complete")
    public ResponseEntity<ApiResponseDto<JobDetail>> complete(HttpServletRequest r, @PathVariable Long id,
                                                              @RequestBody(required = false) CompleteJobRequest body) {
        return ok("Job completed", jobService.complete(currentPilot.id(r), id, body == null ? null : body.completedAt(), needsProof(r)));
    }

    @PostMapping("/me/jobs/{id}/location")
    public ResponseEntity<ApiResponseDto<Void>> jobLocation(HttpServletRequest r, @PathVariable Long id, @RequestBody JobLocationRequest body) {
        jobService.updateJobLocation(currentPilot.id(r), id, body.lat(), body.lng());
        return ok("Location updated", null);
    }

    @GetMapping("/me/earnings")
    public ResponseEntity<ApiResponseDto<Earnings>> earnings(HttpServletRequest r) {
        return ok("Earnings", jobService.earnings(currentPilot.id(r)));
    }

    /** month: 2026-12 */
    @GetMapping("/me/earnings/statement")
    public ResponseEntity<byte[]> statement(HttpServletRequest r, @RequestParam(required = false) String month) {
        byte[] pdf = statementService.pdf(currentPilot.id(r), month);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "attachment; filename=\"V1-earnings.pdf\"").body(pdf);
    }

    @PostMapping("/me/app-errors")
    public ResponseEntity<ApiResponseDto<Void>> appError(HttpServletRequest r, @RequestBody AppErrorRequest body) {
        appErrorService.report(currentPilot.id(r), body);
        return ok("Thanks", null);
    }

    @GetMapping("/me/jobs/{id}/review")
    public ResponseEntity<ApiResponseDto<ReviewForm>> reviewForm(HttpServletRequest r, @PathVariable Long id) {
        return ok("Review", reviewService.pilotForm(currentPilot.id(r), id));
    }

    @PostMapping("/me/jobs/{id}/review")
    public ResponseEntity<ApiResponseDto<ReviewForm>> submitReview(HttpServletRequest r, @PathVariable Long id, @RequestBody ReviewRequest body) {
        return ok("Thanks for your review", reviewService.pilotSubmit(currentPilot.id(r), id, body));
    }

    @GetMapping("/me/drone")
    public ResponseEntity<ApiResponseDto<DroneInfo>> drone(HttpServletRequest r) {
        return ok("Drone", droneService.get(currentPilot.id(r)));
    }

    @PutMapping("/me/drone")
    public ResponseEntity<ApiResponseDto<DroneInfo>> updateDrone(HttpServletRequest r, @RequestBody DroneUpdateRequest body) {
        return ok("Drone details saved", droneService.update(currentPilot.id(r), body));
    }

    @PutMapping("/me/push-token")
    public ResponseEntity<ApiResponseDto<String>> pushToken(HttpServletRequest r, @RequestBody PushTokenRequest body) {
        appService.updatePushToken(currentPilot.id(r), body == null ? null : body.token());
        return ok("Push token saved", "ok");
    }
}
