package com.vayurathaEcom.vayuecom.controller.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotPayoutDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayout;
import com.vayurathaEcom.vayuecom.service.pilot.CurrentPilot;
import com.vayurathaEcom.vayuecom.service.pilot.PilotPayoutService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static com.vayurathaEcom.vayuecom.controller.pilot.PilotController.ok;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class PilotPayoutController {

    private final CurrentPilot currentPilot;
    private final PilotPayoutService payoutService;

    @GetMapping("/pilots/me/payouts")
    public ResponseEntity<ApiResponseDto<PayoutSummary>> myPayouts(HttpServletRequest r) {
        return ok("Payouts", payoutService.summary(currentPilot.id(r)));
    }

    @PutMapping("/pilots/me/payout-account")
    public ResponseEntity<ApiResponseDto<PayoutAccountView>> saveAccount(HttpServletRequest r, @RequestBody PayoutAccountRequest body) {
        return ok("Payout details submitted for verification", payoutService.saveAccount(currentPilot.id(r), body));
    }

    @GetMapping("/admin/pilots/{id}/payout-account")
    public ResponseEntity<ApiResponseDto<AdminPayoutAccount>> adminAccount(@PathVariable Long id) {
        return ok("Payout account", payoutService.adminAccount(id));
    }

    @PatchMapping("/admin/pilots/{id}/payout-account")
    public ResponseEntity<ApiResponseDto<AdminPayoutAccount>> review(@PathVariable Long id, @RequestBody PayoutAccountReviewRequest body) {
        return ok("Payout account updated", payoutService.adminReview(id, body));
    }

    @GetMapping("/admin/pilot-payouts")
    public ResponseEntity<ApiResponseDto<AdminPayoutBoard>> board(@RequestParam(required = false) PilotPayout.Status status) {
        return ok("Pilot payouts", payoutService.board(status));
    }

    @PostMapping("/admin/pilot-payouts/run")
    public ResponseEntity<ApiResponseDto<PayoutRunResult>> payNow(@RequestParam(required = false) Long pilotId) {
        return ok("Payout run finished", payoutService.payNow(pilotId));
    }

    @PostMapping("/admin/pilot-payouts/{id}/sync")
    public ResponseEntity<ApiResponseDto<AdminPayoutBoard>> sync(@PathVariable Long id) {
        payoutService.adminSync(id);
        return ok("Status refreshed", payoutService.board(null));
    }
}