package com.vayurathaEcom.vayuecom.controller.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.service.pilot.PilotDroneService;
import com.vayurathaEcom.vayuecom.service.pilot.PilotOverviewService;
import com.vayurathaEcom.vayuecom.service.pilot.PilotService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.vayurathaEcom.vayuecom.controller.pilot.PilotController.ok;


@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminPilotController {

    private final PilotService pilotService;
    private final PilotDroneService droneService;
    private final PilotOverviewService overviewService;

    @GetMapping("/pilots")
    public ResponseEntity<ApiResponseDto<List<PilotProfileDto>>> list(
            @RequestParam(required = false) PilotStatus status,
            @RequestParam(required = false) Long serviceId) {
        return ok("Pilots", pilotService.adminList(status, serviceId));
    }

    @GetMapping("/pilots/by-service")
    public ResponseEntity<ApiResponseDto<List<ServicePilotCountDto>>> byService() {
        return ok("Pilots by service", pilotService.adminCountsByService());
    }

    @GetMapping("/pilots/{id}")
    public ResponseEntity<ApiResponseDto<PilotProfileDto>> get(@PathVariable Long id) {
        return ok("Pilot", pilotService.adminGet(id));
    }


    @GetMapping("/pilots/{id}/documents")
    public ResponseEntity<ApiResponseDto<List<DocumentItem>>> documents(@PathVariable Long id) {
        return ok("Documents", pilotService.adminDocuments(id));
    }

    @PatchMapping("/pilots/{id}/kyc")
    public ResponseEntity<ApiResponseDto<PilotProfileDto>> kyc(@PathVariable Long id, @RequestBody KycReviewRequest body) {
        return ok("KYC updated", pilotService.adminReviewKyc(id, body));
    }

    @PatchMapping("/pilots/{id}/training")
    public ResponseEntity<ApiResponseDto<PilotProfileDto>> training(@PathVariable Long id, @RequestBody TrainingResultRequest body) {
        return ok("Training result saved", pilotService.adminTrainingResult(id, body));
    }

    /** Final approval: {status: APPROVED|REJECTED|SUSPENDED, note} */
    @PatchMapping("/pilots/{id}/status")
    public ResponseEntity<ApiResponseDto<PilotProfileDto>> status(@PathVariable Long id, @RequestBody PilotStatusRequest body) {
        return ok("Pilot status updated", pilotService.adminUpdateStatus(id, body));
    }

    @PutMapping("/pilots/{id}/specialities")
    public ResponseEntity<ApiResponseDto<PilotProfileDto>> specialities(@PathVariable Long id, @RequestBody PilotSpecialitiesRequest body) {
        return ok("Pilot services updated", pilotService.adminUpdateSpecialities(id, body));
    }

    // ---------- Training sessions ----------

    @GetMapping("/pilot-training-sessions")
    public ResponseEntity<ApiResponseDto<List<TrainingSessionItem>>> sessions() {
        return ok("Training sessions", pilotService.adminSessions());
    }

    @PostMapping("/pilot-training-sessions")
    public ResponseEntity<ApiResponseDto<TrainingSessionItem>> createSession(@RequestBody TrainingSessionRequest body) {
        return ok("Training session created", pilotService.adminSaveSession(null, body));
    }

    @PutMapping("/pilot-training-sessions/{id}")
    public ResponseEntity<ApiResponseDto<TrainingSessionItem>> updateSession(@PathVariable Long id, @RequestBody TrainingSessionRequest body) {
        return ok("Training session updated", pilotService.adminSaveSession(id, body));
    }

    @GetMapping("/pilots/{id}/overview")
    public ResponseEntity<ApiResponseDto<PilotOverview>> overview(@PathVariable Long id) {
        return ok("Pilot overview", overviewService.overview(id));
    }

    @PatchMapping("/pilots/{id}/uin")
    public ResponseEntity<ApiResponseDto<DroneInfo>> reviewUin(@PathVariable Long id, @RequestBody UinReviewRequest body) {
        return ok("UIN updated", droneService.review(id, body));
    }
}