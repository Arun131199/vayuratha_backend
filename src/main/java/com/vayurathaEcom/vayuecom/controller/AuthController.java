package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.UserResponseDto;
import com.vayurathaEcom.vayuecom.enitity.ReferralCodeEntity;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.ReferralCodeRepository;
import com.vayurathaEcom.vayuecom.repository.ReferralRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.AuthService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import com.vayurathaEcom.vayuecom.security.AccessGuard;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor

public class AuthController {
    private static final long MAX_PROFILE_PHOTO_BYTES = 10L * 1024 * 1024;

    private final AuthService authService;
    private final UserRepository userRepository;
    private final ReferralCodeRepository referralCodeRepository;
    private final ReferralRepository referralRepository;
    private final AccessGuard accessGuard;
    private final com.vayurathaEcom.vayuecom.service.OtpService otpService;
    private final com.vayurathaEcom.vayuecom.security.OtpSendGuard sendGuard;
    private final com.vayurathaEcom.vayuecom.service.CloudinaryService cloudinaryService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponseDto<?>> register(@Valid @RequestBody RegisterRequestDto request){
        return toResponseEntity(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponseDto<?>> login(@Valid @RequestBody LoginRequestDto  request){
        return toResponseEntity(authService.login(request));
    }

    /** Login with the registered mobile number: sends the OTP, only to a number that has an account. */
    @PostMapping("/mobile/send-otp")
    public ResponseEntity<ApiResponseDto<?>> sendLoginOtp(@Valid @RequestBody MobileOtpRequest request, jakarta.servlet.http.HttpServletRequest http) {
        sendGuard.acquire(request.mobile(), http); // before looking: nobody can test many numbers
        boolean failed = false;
        try {
            ApiResponseDto<?> problem = authService.mobileLoginProblem(request.mobile());
            if (problem != null) return toResponseEntity(problem);
            ApiResponseDto<?> sent = otpService.sendOtp(request.mobile(), com.vayurathaEcom.vayuecom.enums.OtpType.MOBILE);
            failed = !sent.isSuccess();
            return toResponseEntity(sent);
        } finally {
            if (failed) sendGuard.release(request.mobile());
        }
    }

    @PostMapping("/mobile/login")
    public ResponseEntity<ApiResponseDto<?>> loginWithMobile(@Valid @RequestBody MobileOtpRequest request) {
        return toResponseEntity(authService.loginWithMobile(request));
    }

    /** A logged-in customer (Google login) adds a mobile number. The OTP comes from /api/otp/send. */
    @PostMapping("/mobile/verify")
    public ResponseEntity<ApiResponseDto<?>> verifyMobile(@Valid @RequestBody MobileOtpRequest request) {
        return toResponseEntity(authService.verifyMobile(accessGuard.requireMobileUserId(), request));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponseDto<?>> getUsers(){
        List<UserResponseDto> users = userRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(User::getId))
                .map(this::toUserResponseDto)
                .toList();

        ApiResponseDto<?> response = ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Users fetched successfully")
                .data(users)
                .build();
        return toResponseEntity(response);
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getUserById(@PathVariable Long userId) {
        return userRepository.findById(userId)
                .map(user -> {
                    UserResponseDto userResponse = toUserResponseDto(user);

                    ApiResponseDto<?> response = ApiResponseDto.builder()
                            .success(true)
                            .statusCode(200)
                            .message("User fetched successfully")
                            .data(userResponse)
                            .build();

                    return toResponseEntity(response);
                })
                .orElseGet(() -> {
                    ApiResponseDto<?> response = ApiResponseDto.builder()
                            .success(false)
                            .statusCode(404)
                            .message("User not found")
                            .data(null)
                            .build();

                    return toResponseEntity(response);
                });
    }

    @PatchMapping("/push-token")
    public ResponseEntity<ApiResponseDto<?>> updatePushToken(@RequestBody Map<String, Object> body) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        User owner = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "User not found"
                        )
                );

        Object rawToken = body.get("token");

        if (!body.containsKey("token")|| (rawToken != null&& (!(rawToken instanceof String)
                || !((String) rawToken).matches("^(ExponentPushToken|ExpoPushToken)\\[[A-Za-z0-9_-]+\\]$" ))
        )) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Expo push token");
        }

        userRepository.updatePushToken(owner.getId(), (String) rawToken,
                rawToken != null && Boolean.TRUE.equals(body.get("sounds")));
        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message("Push token updated successfully")
                        .build()
        );
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<ApiResponseDto<?>> handlePushTokenError(
            org.springframework.web.server.ResponseStatusException error
    ) {

        return ResponseEntity.status(error.getStatusCode()).body(
                ApiResponseDto.builder()
                        .success(false)
                        .statusCode(error.getStatusCode().value())
                        .message(
                                error.getReason() == null
                                        ? "Push token request rejected"
                                        : error.getReason()
                        )
                        .build()
        );
    }

    private UserResponseDto toUserResponseDto(User user) {
        return UserResponseDto.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .mobile(user.getMobile())
                .profileImage(user.getProfileImage())
                .authProvider(user.getAuthProvider())
                .mobileVerified(user.getMobileVerified())
                .emailVerified(user.getEmailVerified())
                .active(user.getActive())
                .referralCode(
                        referralCodeRepository.findByUserId(user.getId())
                                .map(ReferralCodeEntity::getCode)
                                .orElse(null)
                )
                .referredById(
                        user.getReferredBy() != null
                                ? user.getReferredBy().getId()
                                : null
                )
                .referralCount(
                        referralRepository.countByReferrerId(user.getId())
                )
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }


    private ResponseEntity<ApiResponseDto<?>> toResponseEntity(ApiResponseDto<?> response) {
        HttpStatus status = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @PostMapping("/google")
    public ResponseEntity<ApiResponseDto<?>> googleAuth(@Valid @RequestBody GoogleAuthRequestDto  request){
        return authService.googleAuth(request);
    }

    @GetMapping("/me")
    public ApiResponseDto<?> getMyself() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return ApiResponseDto.builder().success(true).message("Authenticated").data(email).build();
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponseDto<?>> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        request.setUserId(accessGuard.requireMobileUserId()); // never trust the id sent by the app
        return toResponseEntity(authService.updateProfile(request));
    }

    /** Stores the customer's new profile photo and gives its link; PUT /profile then saves that link. */
    @PostMapping(value = "/profile/photo", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> uploadProfilePhoto(@RequestPart("photo") org.springframework.web.multipart.MultipartFile photo) {
        accessGuard.requireMobileUserId();
        String type = photo.getContentType();
        if (photo.isEmpty() || type == null || !type.toLowerCase(java.util.Locale.ROOT).startsWith("image/")) {
            throw new IllegalArgumentException("Please choose a photo");
        }
        if (photo.getSize() > MAX_PROFILE_PHOTO_BYTES) {
            throw new IllegalArgumentException("The photo is too large. Please choose one up to 10 MB");
        }
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200).message("Photo uploaded")
                .data(cloudinaryService.uploadFile(photo, "profiles")).build());
    }

    @DeleteMapping("/account")
    public ResponseEntity<ApiResponseDto<?>> deleteAccount(Authentication authentication) {
        ApiResponseDto<?> response = authService.deleteAccount(accessGuard.requireMobileUserId());
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponseDto<?>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return toResponseEntity(authService.resetPassword(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponseDto<?>> refresh(@RequestBody Map<String, String> body) {
        String refreshToken = body.get("refreshToken");
        return toResponseEntity(authService.refreshToken(refreshToken, Boolean.parseBoolean(body.get("keepSession"))));
    }

    /** Ends this phone's session only. The refresh token itself is the proof, so an expired login can still log out. */
    @PostMapping("/logout")
    public ResponseEntity<ApiResponseDto<?>> logout(@RequestBody Map<String, String> body) {
        return toResponseEntity(authService.logout(body.get("refreshToken")));
    }

}
