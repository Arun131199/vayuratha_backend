package com.vayurathaEcom.vayuecom.controller.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.pilot.PilotAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static com.vayurathaEcom.vayuecom.controller.pilot.PilotController.ok;


@RestController
@RequestMapping("/api/v1/pilot-auth")
@RequiredArgsConstructor
public class PilotAuthController {

    private final PilotAuthService authService;
    private final com.vayurathaEcom.vayuecom.security.OtpSendGuard sendGuard;

    @PostMapping("/send-otp")
    public ResponseEntity<ApiResponseDto<String>> sendOtp(@RequestBody SendOtpRequest body, jakarta.servlet.http.HttpServletRequest http) {
        sendGuard.acquire(body.mobile(), http);
        boolean sent = false;
        try {
            String mobile = authService.sendOtp(body);
            sent = true;
            return ok("OTP sent", mobile);
        } finally {
            if (!sent) sendGuard.release(body.mobile());
        }
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponseDto<AuthResponse>> verifyOtp(@RequestBody VerifyOtpRequest body) {
        return ok("Signed in", authService.verifyOtp(body));
    }

    @GetMapping(value = "/verify-email", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> verifyEmail(@RequestParam(required = false) String token) {
        boolean ok = authService.verifyEmail(token);
        String title = ok ? "Email verified ✅" : "Link expired or invalid";
        String text = ok ? "Go back to the Vayuratha Partner app and tap <b>I've verified my email</b>."
                : "Open the Vayuratha Partner app and send a new verification link.";
        String html = """
                <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>Vayuratha Partner</title></head>
                <body style="font-family:Arial,sans-serif;background:#F3F5F8;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0">
                <div style="background:#fff;border-radius:16px;padding:28px;max-width:360px;text-align:center;box-shadow:0 4px 16px rgba(0,0,0,.06)">
                <h2 style="color:%s;margin-top:0">%s</h2><p style="color:#444">%s</p></div></body></html>
                """.formatted(ok ? "#0B6E4F" : "#B45309", title, text);
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html);
    }
}

