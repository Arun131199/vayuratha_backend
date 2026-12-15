package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.OtpVerifyRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.UserOtp;
import com.vayurathaEcom.vayuecom.enums.OtpType;
import com.vayurathaEcom.vayuecom.repository.UserOtpRepository;
import com.vayurathaEcom.vayuecom.service.EmailService;
import com.vayurathaEcom.vayuecom.service.OtpService;
import com.vayurathaEcom.vayuecom.service.SmsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class OtpServiceImpl implements OtpService {
    private final UserOtpRepository userOtpRepository;
    private final EmailService emailService;
    private final SmsService smsService;

    private static final SecureRandom random = new SecureRandom();
    private static final int OTP_VALID_SECONDS =180;
    private static final int RESEND_GAP_SECONDS = 30;
    private static final int MAX_ATTEMPTS = 5;
    /** A verified OTP must be used (register / reset password / save profile) within this time. */
    private static final int VERIFIED_VALID_MINUTES = 30;
    private static final String MOBILE_REGEX = "^[6-9]\\d{9}$";
    private static final String EMAIL_REGEX = "^[\\w.+-]+@[\\w-]+\\.[a-zA-Z]{2,}$";

    @Override
    public ApiResponseDto<?> sendOtp(String identifier, OtpType otpType) {
        if (otpType == OtpType.MOBILE && !identifier.matches(MOBILE_REGEX)) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Invalid Mobile Number")
                    .build();
        }

        if (otpType == OtpType.EMAIL && !identifier.matches(EMAIL_REGEX)) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Invalid Email Address")
                    .build();
        }

        boolean justSent = userOtpRepository.findTopByIdentifierAndOtpTypeOrderByCreatedAtDesc(identifier, otpType)
                .map(last -> last.getCreatedAt().isAfter(LocalDateTime.now().minusSeconds(RESEND_GAP_SECONDS)))
                .orElse(false);
        if (justSent) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(429)
                    .message("OTP already sent. Please wait 30 seconds before requesting another one")
                    .build();
        }

        String otp = generateOtp();
        userOtpRepository.deleteByIdentifierAndOtpType(identifier, otpType);

        UserOtp userOtp = UserOtp.builder()
                .identifier(identifier)
                .otp(otp)
                .otpType(otpType)
                .verified(false)
                .expiryTime(LocalDateTime.now().plusSeconds(OTP_VALID_SECONDS))
                .build();
        userOtpRepository.save(userOtp);

        try {
            if (otpType == OtpType.MOBILE) {
                smsService.sendOtp(identifier, otp);
            } else {
                emailService.sendEmail(identifier, otp);
            }
        } catch (Exception e) {
            log.error("Failed to send OTP to {} ({}): {}", identifier, otpType, e.getMessage(), e);
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(500)
                    .message("Failed to send OTP. Please try again")
                    .build();
        }

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("OTP sent successfully")
                .data(identifier)
                .build();
    }

    @Override
    public ApiResponseDto<?> verifyOtp(OtpVerifyRequestDto request) {
        UserOtp userOtp = userOtpRepository.findTopByIdentifierAndOtpTypeOrderByCreatedAtDesc(
                request.getIdentifier(), request.getOtpType()
        ).orElse(null);

        if (userOtp == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Invalid OTP")
                    .build();
        }

        if (userOtpRepository.countAttempt(userOtp.getId(), MAX_ATTEMPTS) == 0) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(429)
                    .message("Too many wrong attempts. Please request a new OTP")
                    .build();
        }

        // The app verifies once and then sends the same OTP again with the final request.
        // The OTP must still match: "already verified" alone proves nothing about the caller.
        if (Boolean.TRUE.equals(userOtp.getVerified())) {
            boolean ok = userOtp.getOtp().equals(request.getOtp()) && isFresh(userOtp);
            return ApiResponseDto.builder()
                    .success(ok)
                    .statusCode(ok ? 200 : 400)
                    .message(ok ? "Already Verified" : "Invalid or expired OTP. Please request a new one")
                    .build();
        }


        if (userOtp.getExpiryTime().isBefore(LocalDateTime.now())) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("OTP expired. Please request a new OTP again")
                    .build();
        }

        if (!userOtp.getOtp().equals(request.getOtp())) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Invalid OTP")
                    .build();
        }

        userOtpRepository.markVerified(userOtp.getId());

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("OTP Verified Successfully")
                .build();
    }

    @Override
    public boolean isVerified(String identifier, OtpType otpType) {
        return userOtpRepository.findTopByIdentifierAndOtpTypeOrderByCreatedAtDesc(identifier, otpType)
                .map(o -> Boolean.TRUE.equals(o.getVerified()) && isFresh(o))
                .orElse(false);
    }

    @Override
    public void consume(String identifier, OtpType otpType) {
        userOtpRepository.deleteByIdentifierAndOtpType(identifier, otpType);
    }

    private static boolean isFresh(UserOtp otp) {
        return otp.getCreatedAt().isAfter(LocalDateTime.now().minusMinutes(VERIFIED_VALID_MINUTES));
    }

    private String generateOtp() {
        int otp = 100000 + random.nextInt(900000);
        return String.valueOf(otp);
    }
}
