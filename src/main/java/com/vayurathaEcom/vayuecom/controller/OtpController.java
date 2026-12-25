package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.OtpVerifyRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.SendOtpRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.OtpService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/otp")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class OtpController {
    private final OtpService otpService;
    private final com.vayurathaEcom.vayuecom.security.OtpSendGuard sendGuard;
    private final com.vayurathaEcom.vayuecom.security.integrity.PlayIntegrityService integrity;

    @PostMapping("/send")
    public ResponseEntity<ApiResponseDto<?>> sendOtp(@Valid @RequestBody SendOtpRequestDto requestDto, jakarta.servlet.http.HttpServletRequest http){
        // The other types are the dashboard's own login codes, asked for from a browser
        if (requestDto.getOtpType() == com.vayurathaEcom.vayuecom.enums.OtpType.MOBILE
                || requestDto.getOtpType() == com.vayurathaEcom.vayuecom.enums.OtpType.EMAIL) {
            integrity.check(http);
        }
        sendGuard.acquire(requestDto.getIdentifier(), http);
        boolean sent = false;
        try {
            ApiResponseDto<?> response = otpService.sendOtp(requestDto.getIdentifier(),requestDto.getOtpType());
            sent = response.isSuccess();
            return toResponseEntity(response);
        } finally {
            if (!sent) sendGuard.release(requestDto.getIdentifier());
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<ApiResponseDto<?>> verifyOtp(@Valid @RequestBody OtpVerifyRequestDto requestDto){
        return toResponseEntity(otpService.verifyOtp(requestDto));
    }

    private ResponseEntity<ApiResponseDto<?>> toResponseEntity(ApiResponseDto<?> response) {
        HttpStatus status = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
