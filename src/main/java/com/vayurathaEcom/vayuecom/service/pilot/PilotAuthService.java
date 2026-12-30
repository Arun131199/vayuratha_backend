package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotOtp;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotOtpPurpose;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotOtpRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.security.JwtUtils;
import com.vayurathaEcom.vayuecom.service.SmsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Slf4j
@Service
@RequiredArgsConstructor
public class PilotAuthService {

    private static final String MOBILE_REGEX = "^[6-9]\\d{9}$";
    private static final int OTP_VALID_MINUTES = 5;
    private static final int MAX_VERIFY_ATTEMPTS = 5;
    private static final int RESEND_GAP_SECONDS = 30;
    private static final int MAX_OTPS_PER_HOUR = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PilotRepository pilotRepository;
    private final PilotOtpRepository otpRepository;
    private final SmsService smsService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final PilotAppService pilotAppService;
    private final PilotAccountService accountService;

    @Transactional
    public String sendOtp(SendOtpRequest req) {
        if (req == null || req.purpose() == null) throw new IllegalArgumentException("purpose is required");
        String mobile = normaliseMobile(req.mobile());

        boolean exists = pilotRepository.existsByMobile(mobile);
        if (req.purpose() == PilotOtpPurpose.LOGIN && !exists) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No partner account for this number. Please become a partner.");
        }
        if (req.purpose() == PilotOtpPurpose.REGISTER) {
            if (exists) throw new ResponseStatusException(HttpStatus.CONFLICT, "This number is already registered. Please sign in.");
            if (isBlank(req.fullName())) throw new IllegalArgumentException("Full name is required");
            if (isBlank(req.city())) throw new IllegalArgumentException("Select your city");
        }

        LocalDateTime now = LocalDateTime.now();
        otpRepository.findTopByMobileAndPurposeOrderByCreatedAtDesc(mobile, req.purpose()).ifPresent(last -> {
            if (last.getCreatedAt() != null && last.getCreatedAt().isAfter(now.minusSeconds(RESEND_GAP_SECONDS))) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Please wait 30 seconds before requesting another OTP");
            }
        });
        if (otpRepository.countByMobileAndCreatedAtAfter(mobile, now.minusHours(1)) >= MAX_OTPS_PER_HOUR) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many OTP requests. Try again after an hour");
        }

        String otp = String.valueOf(100000 + RANDOM.nextInt(900000));
        otpRepository.save(PilotOtp.builder()
                .mobile(mobile)
                .purpose(req.purpose())
                .otpHash(passwordEncoder.encode(otp))
                .expiresAt(now.plusMinutes(OTP_VALID_MINUTES))
                .fullName(trimOrNull(req.fullName()))
                .city(trimOrNull(req.city()))
                .build());

        try {
            smsService.sendOtp(mobile, otp);
        } catch (Exception e) {
            log.error("Pilot OTP SMS failed for {}: {}", mobile, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not send OTP. Please try again");
        }
        return mobile;
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse verifyOtp(VerifyOtpRequest req) {
        if (req == null || req.purpose() == null) throw new IllegalArgumentException("purpose is required");
        String mobile = normaliseMobile(req.mobile());
        String otp = req.otp() == null ? "" : req.otp().trim();

        PilotOtp row = otpRepository.findTopByMobileAndPurposeOrderByCreatedAtDesc(mobile, req.purpose())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please request an OTP first"));

        if (Boolean.TRUE.equals(row.getUsed())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP already used. Request a new one");
        if (row.getExpiresAt().isBefore(LocalDateTime.now())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP expired. Request a new one");
        if (row.getAttempts() != null && row.getAttempts() >= MAX_VERIFY_ATTEMPTS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many wrong attempts. Request a new OTP");
        }
        if (!passwordEncoder.matches(otp, row.getOtpHash())) {
            row.setAttempts((row.getAttempts() == null ? 0 : row.getAttempts()) + 1);
            otpRepository.save(row);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incorrect OTP");
        }
        row.setUsed(true);
        otpRepository.save(row);

        Pilot pilot;
        boolean restored = false;
        if (req.purpose() == PilotOtpPurpose.REGISTER) {
            if (pilotRepository.existsByMobile(mobile)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This number is already registered. Please sign in.");
            }
            pilot = pilotRepository.save(Pilot.builder()
                    .mobile(mobile)
                    .fullName(row.getFullName())
                    .city(row.getCity())
                    .build());
            log.info("New pilot registered: id={} mobile={}", pilot.getId(), mobile);
        } else {
            pilot = pilotRepository.findByMobile(mobile)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Partner account not found"));
            restored = accountService.keepAccount(pilot);
        }

        String token = jwtUtils.generatePilotToken(mobile, pilot.getId());
        return new AuthResponse(token, pilotAppService.me(pilot.getId()), restored);
    }

    /** Email la irukura link click pannina varum. */
    @Transactional
    public boolean verifyEmail(String token) {
        if (isBlank(token)) return false;
        return pilotRepository.findByEmailVerifyTokenHash(sha256(token.trim()))
                .filter(p -> p.getEmailVerifyExpiresAt() != null && p.getEmailVerifyExpiresAt().isAfter(LocalDateTime.now()))
                .map(p -> {
                    p.setEmailVerified(true);
                    p.setEmailVerifyTokenHash(null);
                    p.setEmailVerifyExpiresAt(null);
                    pilotRepository.save(p);
                    return true;
                })
                .orElse(false);
    }

    static String sha256(String value) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static String normaliseMobile(String raw) {
        if (raw == null) throw new IllegalArgumentException("Mobile number is required");
        String m = raw.replaceAll("[\\s-]", "");
        if (m.startsWith("+91")) m = m.substring(3);
        else if (m.length() == 12 && m.startsWith("91")) m = m.substring(2);
        if (!m.matches(MOBILE_REGEX)) throw new IllegalArgumentException("Enter a valid 10-digit mobile number");
        return m;
    }

    private static boolean isBlank(String s) { return s == null || s.isBlank(); }

    private static String trimOrNull(String s) { return isBlank(s) ? null : s.trim(); }
}
