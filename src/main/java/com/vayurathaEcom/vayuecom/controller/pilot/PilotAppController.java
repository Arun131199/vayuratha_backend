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

    @GetMapping("/services")
    public ResponseEntity<ApiResponseDto<List<ServiceOption>>> services() {
        return ok("Services", appService.serviceOptions());
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponseDto<PilotMe>> me(HttpServletRequest r) {
        return ok("Profile", appService.me(currentPilot.id(r)));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponseDto<String>> deleteAccount(HttpServletRequest r) {
        accountService.delete(currentPilot.id(r));
        return ok("Account deleted", "ok");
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

    @PostMapping("/me/jobs/{id}/accept")
    public ResponseEntity<ApiResponseDto<JobDetail>> accept(HttpServletRequest r, @PathVariable Long id) {
        return ok("Job accepted", jobService.accept(currentPilot.id(r), id));
    }

    @PostMapping("/me/jobs/{id}/decline")
    public ResponseEntity<ApiResponseDto<Void>> decline(HttpServletRequest r, @PathVariable Long id) {
        jobService.decline(currentPilot.id(r), id);
        return ok("Job declined", null);
    }

    @PostMapping("/me/jobs/{id}/arrived")
    public ResponseEntity<ApiResponseDto<JobDetail>> arrived(HttpServletRequest r, @PathVariable Long id) {
        return ok("Marked arrived", jobService.arrived(currentPilot.id(r), id));
    }

    @PostMapping("/me/jobs/{id}/start")
    public ResponseEntity<ApiResponseDto<JobDetail>> start(HttpServletRequest r, @PathVariable Long id, @RequestBody StartJobRequest body) {
        return ok("Job started", jobService.start(currentPilot.id(r), id, body.otp()));
    }

    @PostMapping("/me/jobs/{id}/complete")
    public ResponseEntity<ApiResponseDto<JobDetail>> complete(HttpServletRequest r, @PathVariable Long id) {
        return ok("Job completed", jobService.complete(currentPilot.id(r), id));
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
