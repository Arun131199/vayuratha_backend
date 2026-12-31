package com.vayurathaEcom.vayuecom.serviceImpl;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.LoginResponseDTO;
import com.vayurathaEcom.vayuecom.enitity.ReferralCodeEntity;
import com.vayurathaEcom.vayuecom.enitity.RefreshToken;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.AuthProvider;
import com.vayurathaEcom.vayuecom.enums.OtpType;
import com.vayurathaEcom.vayuecom.repository.ReferralCodeRepository;
import com.vayurathaEcom.vayuecom.repository.RefreshTokenRepository;
import com.vayurathaEcom.vayuecom.repository.UserOtpRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.security.JwtUtils;
import com.vayurathaEcom.vayuecom.service.AuthService;
import com.vayurathaEcom.vayuecom.service.OtpService;
import com.vayurathaEcom.vayuecom.service.ReferralService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.security.GeneralSecurityException;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final UserOtpRepository userOtpRepository;
    private final JwtUtils jwtUtils;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ReferralCodeService referralCodeService;

    private final ReferralService referralService;
    private final ReferralCodeRepository referralCodeRepository;
    private final com.vayurathaEcom.vayuecom.security.LoginAttemptGuard loginAttempts;


    @Value("${jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    private String createRefreshToken(Long userId) {
        // each phone keeps its own session: only this user's expired ones are removed
        refreshTokenRepository.deleteByUserIdAndExpiryDateBefore(userId, java.time.LocalDateTime.now());

        String token = java.util.UUID.randomUUID().toString();
        RefreshToken refreshToken = RefreshToken.builder()
                .token(token)
                .userId(userId)
                .expiryDate(java.time.LocalDateTime.now().plusSeconds(refreshExpirationMs / 1000))
                .build();
        refreshTokenRepository.save(refreshToken);
        return token;
    }

    @Override
    @Transactional
    public ApiResponseDto<?> register(RegisterRequestDto request){
        String enteredCode = request.getReferralCode();
        User referrer=null;
        if(userRepository.existsByMobile(request.getMobile())){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(409)
                    .message("Mobile Number already exists")
                    .build();
        }

        if(userRepository.existsByEmail(request.getEmail())){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(409)
                    .message("Email already exists")
                    .build();
        }

        if(!request.getPassword().equals(request.getConfirmPassword())){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Password and Confirm Password not match")
                    .build();
        }

        if(!otpService.isVerified(request.getMobile(), OtpType.MOBILE)){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Mobile number not verified")
                    .build();
        }

        if (enteredCode != null && !enteredCode.isBlank()) {

            ReferralCodeEntity referralCodeEntity =
                    referralCodeRepository.findByCodeIgnoreCase(enteredCode.trim())
                            .orElse(null);

            if (referralCodeEntity == null) {
                return ApiResponseDto.builder()
                        .success(false)
                        .statusCode(400)
                        .message("Invalid referral code")
                        .build();
            }

            referrer = userRepository.findById(referralCodeEntity.getUserId())
                    .orElse(null);

            if (referrer == null) {
                return ApiResponseDto.builder()
                        .success(false)
                        .statusCode(400)
                        .message("Referral code owner not found")
                        .build();
            }
        }

        User user=User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .mobile(request.getMobile())
                .password(passwordEncoder.encode(request.getPassword()))
                .profileImage(request.getProfileImage() != null ? request.getProfileImage() : "")
                .authProvider(AuthProvider.LOCAL)
                .emailVerified(false)
                .mobileVerified(true)
                .active(true)
                .referralCode(referralCodeService.generateReferralCode())
                .referredBy(referrer)
                .build();
        userRepository.save(user);
        if (enteredCode != null && !enteredCode.isBlank()) {
            referralService.applyReferral(user.getId(), enteredCode.trim());
        }

        userOtpRepository.deleteByIdentifierAndOtpType(request.getMobile(),OtpType.MOBILE);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("User has been registered successfully")
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> login(LoginRequestDto request) {
        loginAttempts.check("mobile", request.getEmail());
        User user=userRepository.findByEmail(request.getEmail()).orElse(null);
        if(user==null){
            loginAttempts.failed("mobile", request.getEmail());
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(401)
                    .message("Invalid email or password")
                    .build();
        }

        if(!passwordEncoder.matches(request.getPassword(),user.getPassword())){
            loginAttempts.failed("mobile", request.getEmail());
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(401)
                    .message("Invalid email or password")
                    .build();
        }

        loginAttempts.succeeded("mobile", request.getEmail());
        if (Boolean.FALSE.equals(user.getActive())) {
            return disabledAccount();
        }
        String token=jwtUtils.generateToken(user.getEmail(),user.getId());
        String refreshToken = createRefreshToken(user.getId());
        LoginResponseDTO response=LoginResponseDTO.builder()
                .token(token)
                .refreshToken(refreshToken)
                .id(user.getId())
                .mobile(user.getMobile())
                .email(user.getEmail())
                .profileImage(user.getProfileImage())
                .name(user.getName())
                .build();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Login Successful")
                .data(response)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> mobileLoginProblem(String mobile) {
        User user = userRepository.findByMobile(mobile).orElse(null);
        if (user == null) return failed(404, "No account with this mobile number. Please sign up, or continue with Google");
        return Boolean.FALSE.equals(user.getActive()) ? disabledAccount() : null;
    }

    @Override
    @Transactional
    public ApiResponseDto<?> loginWithMobile(MobileOtpRequest request) {
        ApiResponseDto<?> wrong = checkMobileOtp(request);
        if (wrong != null) return wrong;
        ApiResponseDto<?> problem = mobileLoginProblem(request.mobile());
        if (problem != null) return problem;
        User user = userRepository.findByMobile(request.mobile()).orElseThrow();
        otpService.consume(request.mobile(), OtpType.MOBILE);
        user.setMobileVerified(true);
        userRepository.save(user);
        return ApiResponseDto.builder().success(true).statusCode(200).message("Login Successful").data(buildLoginResponse(user)).build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> verifyMobile(Long userId, MobileOtpRequest request) {
        ApiResponseDto<?> wrong = checkMobileOtp(request);
        if (wrong != null) return wrong;
        if (userRepository.existsByMobileAndIdNot(request.mobile(), userId)) {
            return failed(409, "This number already has another account. Log out and log in with this mobile number");
        }
        User user = userRepository.findById(userId).orElseThrow();
        otpService.consume(request.mobile(), OtpType.MOBILE);
        user.setMobile(request.mobile());
        user.setMobileVerified(true);
        userRepository.save(user);
        return ApiResponseDto.builder().success(true).statusCode(200).message("Mobile number verified")
                .data(java.util.Map.of("mobile", user.getMobile())).build();
    }

    /** The answer for a missing or wrong OTP; null when it is right. */
    private ApiResponseDto<?> checkMobileOtp(MobileOtpRequest request) {
        if (request.otp() == null || request.otp().isBlank()) return failed(400, "Please enter the OTP");
        ApiResponseDto<?> result = otpService.verifyOtp(OtpVerifyRequestDto.builder()
                .identifier(request.mobile()).otp(request.otp().trim()).otpType(OtpType.MOBILE).build());
        return result.isSuccess() ? null : result;
    }

    private static ApiResponseDto<?> failed(int status, String message) {
        return ApiResponseDto.builder().success(false).statusCode(status).message(message).build();
    }

    @Override
    @Transactional
    public ResponseEntity<ApiResponseDto<?>> googleAuth(GoogleAuthRequestDto request) {
        GoogleIdToken idToken;
        try {
            idToken=googleIdTokenVerifier.verify(request.getIdToken());
        }catch (GeneralSecurityException| IOException e){
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                    ApiResponseDto.builder()
                            .success(false)
                            .message("Could not verify Google token")
                            .build()
            );
        }

        if(idToken==null){
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    ApiResponseDto.builder()
                            .success(false)
                            .message("Invalid or expired Google token")
                            .build()
            );
        }

        GoogleIdToken.Payload payload=idToken.getPayload();
        String googleId=payload.getSubject();
        String email=payload.getEmail();
        Boolean emailVerified=payload.getEmailVerified();
        String name=(String) payload.get("name");
        String picture=(String) payload.get("picture");

        if(!Boolean.TRUE.equals(emailVerified)){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    ApiResponseDto.builder()
                            .success(false)
                            .message("Google email not verified")
                            .build()
            );
        }

        User user=userRepository.findByEmail(email).orElse(null);
        boolean isNewUser = user == null;

        if(isNewUser){
            user = User.builder()
                    .name(name != null ? name : "Google User")
                    .email(email)
                    .password(passwordEncoder.encode(java.util.UUID.randomUUID().toString()))
                    .profileImage(picture)
                    .authProvider(AuthProvider.GOOGLE)
                    .providerId(googleId)
                    .emailVerified(true)
                    .mobileVerified(false) // the app asks for the number right after this login
                    .active(true)
                    .build();
            userRepository.save(user);
        }else if(user.getAuthProvider()==AuthProvider.LOCAL){
            user.setAuthProvider(AuthProvider.GOOGLE);
            user.setProviderId(googleId);
            user.setEmailVerified(true);
            userRepository.save(user);
        }

        if (Boolean.FALSE.equals(user.getActive())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(disabledAccount());
        }
        ApiResponseDto<?> response=ApiResponseDto.builder()
                .success(true)
                .message(isNewUser?"Account created via Google":"Google Sign-In successful")
                .data(buildLoginResponse(user))
                .build();

        return ResponseEntity.status(isNewUser?HttpStatus.CREATED:HttpStatus.OK).body(response);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> refreshToken(String refreshTokenValue, boolean keepSession) {
        RefreshToken stored = refreshTokenRepository.findByToken(refreshTokenValue).orElse(null);

        if (stored == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(401)
                    .message("Invalid refresh token")
                    .build();
        }

        if (stored.getExpiryDate().isBefore(java.time.LocalDateTime.now())) {
            refreshTokenRepository.delete(stored);
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(401)
                    .message("Refresh token expired. Please login again")
                    .build();
        }

        User user = userRepository.findById(stored.getUserId()).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("User not found")
                    .build();
        }

        if (Boolean.FALSE.equals(user.getActive())) {
            return disabledAccount();
        }

        String newAccessToken = jwtUtils.generateToken(user.getEmail(), user.getId());
        String newRefreshToken;
        if (keepSession) {
            // Same token, longer life. If the reply is lost on a weak network the phone can simply ask again,
            // so the user stays logged in until they log out.
            stored.setExpiryDate(java.time.LocalDateTime.now().plusSeconds(refreshExpirationMs / 1000));
            refreshTokenRepository.save(stored);
            newRefreshToken = stored.getToken();
        } else {
            // App versions before keepSession never save the new token, so they must be sent to login as before
            refreshTokenRepository.delete(stored);
            newRefreshToken = createRefreshToken(user.getId());
        }

        LoginResponseDTO response = LoginResponseDTO.builder()
                .token(newAccessToken)
                .refreshToken(newRefreshToken)
                .id(user.getId())
                .mobile(user.getMobile())
                .email(user.getEmail())
                .profileImage(user.getProfileImage())
                .name(user.getName())
                .build();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Token refreshed successfully")
                .data(response)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> logout(String refreshTokenValue) {
        if (refreshTokenValue != null && !refreshTokenValue.isBlank()) {
            refreshTokenRepository.deleteByToken(refreshTokenValue);
        }
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Logged out")
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateProfile(UpdateProfileRequest request) {
        User user = userRepository.findById(request.getUserId()).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("User not found")
                    .build();
        }

        if (!user.getEmail().equalsIgnoreCase(request.getEmail())
                && userRepository.existsByEmailAndIdNot(request.getEmail(), user.getId())) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(409)
                    .message("Email already in use")
                    .build();
        }

        if (!request.getMobile().equals(user.getMobile())
                && userRepository.existsByMobileAndIdNot(request.getMobile(), user.getId())) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(409)
                    .message("Mobile number already in use")
                    .build();
        }

        // the new email / mobile must really belong to this person
        if (!request.getMobile().equals(user.getMobile())
                && !otpService.isVerified(request.getMobile(), OtpType.MOBILE)) {
            return notVerified("Please verify your new mobile number with the OTP");
        }
        if (!user.getEmail().equalsIgnoreCase(request.getEmail())
                && !otpService.isVerified(request.getEmail(), OtpType.EMAIL)) {
            return notVerified("Please verify your new email with the OTP. Change your email and mobile one at a time");
        }
        if (!request.getMobile().equals(user.getMobile())) user.setMobileVerified(true);
        otpService.consume(request.getMobile(), OtpType.MOBILE);
        otpService.consume(request.getEmail(), OtpType.EMAIL);

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setMobile(request.getMobile());
        if (request.getProfileImage() != null) {
            user.setProfileImage(request.getProfileImage());
        }
        userRepository.save(user);

        // fresh tokens: the old one carries the old email, and the app replaces its saved user with this data
        LoginResponseDTO response = buildLoginResponse(user);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Profile updated successfully")
                .data(response)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteAccount(Long userId) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("User not found")
                    .build();
        }
        refreshTokenRepository.deleteByUserId(userId);
        userRepository.delete(user);
        log.info("Account deleted for user: {}", userId);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Account deleted successfully")
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> resetPassword(ResetPasswordRequest request) {
        User user = userRepository.findByEmail(request.getEmail()).orElse(null);

        if (user == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("No account found with this email")
                    .build();
        }

        ApiResponseDto<?> verifyResult = otpService.verifyOtp(
                OtpVerifyRequestDto.builder()
                        .identifier(request.getEmail())
                        .otp(request.getOtp())
                        .otpType(OtpType.EMAIL)
                        .build()
        );

        if (!verifyResult.isSuccess()) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Invalid or expired OTP")
                    .build();
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        refreshTokenRepository.deleteByUserId(user.getId());
        otpService.consume(request.getEmail(), OtpType.EMAIL);

        log.info("Password reset for user: {}", user.getEmail());

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Password reset successfully. Please login with your new password")
                .build();
    }


    private static ApiResponseDto<?> disabledAccount() {
        return ApiResponseDto.builder()
                .success(false)
                .statusCode(403)
                .message("Your account is disabled. Please contact support")
                .build();
    }

    private static ApiResponseDto<?> notVerified(String message) {
        return ApiResponseDto.builder()
                .success(false)
                .statusCode(400)
                .message(message)
                .build();
    }

    private LoginResponseDTO buildLoginResponse(User user){
        String token=jwtUtils.generateToken(user.getEmail(),user.getId());
        String refreshToken = createRefreshToken(user.getId());
        return LoginResponseDTO.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .mobile(user.getMobile())
                .profileImage(user.getProfileImage())
                .token(token)
                .refreshToken(refreshToken)
                .build();
    }
}
