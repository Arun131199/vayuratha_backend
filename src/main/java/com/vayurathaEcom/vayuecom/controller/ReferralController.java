package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.service.ReferralService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/referrals")
@RequiredArgsConstructor
public class ReferralController {

    private final ReferralService referralService;
    private final com.vayurathaEcom.vayuecom.security.AccessGuard accessGuard;

    @GetMapping("/me/{userId}")
    public ResponseEntity<Map<String, Object>> myReferral(@PathVariable Long userId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("code", referralService.getOrCreateCode(userId));
        data.put("referralCount", referralService.getReferralCount(userId));
        return ResponseEntity.ok(body(true, 200, "Referral info fetched", data));
    }

    @PostMapping("/apply")
    public ResponseEntity<Map<String, Object>> apply(@RequestBody Map<String, Object> request) {
        try {
            Long userId = accessGuard.requireMobileUserId();
            String code = String.valueOf(request.get("code"));
            referralService.applyReferral(userId, code);
            return ResponseEntity.ok(body(true, 200, "Referral applied", null));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(body(false, 400, com.vayurathaEcom.vayuecom.exception.FriendlyMessage.of(e, "This referral code could not be applied"), null));
        }
    }

    private Map<String, Object> body(boolean success, int status, String message, Object data) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("success", success);
        map.put("statusCode", status);
        map.put("message", message);
        map.put("data", data);
        return map;
    }
}