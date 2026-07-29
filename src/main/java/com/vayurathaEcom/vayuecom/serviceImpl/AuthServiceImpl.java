package com.vayurathaEcom.vayuecom.serviceImpl;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.vayurathaEcom.vayuecom.DTO.request.GoogleAuthRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.LoginRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.RegisterRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.LoginResponseDTO;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.AuthProvider;
import com.vayurathaEcom.vayuecom.enums.OtpType;
import com.vayurathaEcom.vayuecom.repository.UserOtpRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.security.JwtUtils;
import com.vayurathaEcom.vayuecom.service.AuthService;
import com.vayurathaEcom.vayuecom.service.OtpService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.security.GeneralSecurityException;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final UserOtpRepository userOtpRepository;

    private final JwtUtils jwtUtils;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;

    @Override
    @Transactional
    public ApiResponseDto<?> register(RegisterRequestDto request){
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
                .build();
        userRepository.save(user);

        userOtpRepository.deleteByIdentifierAndOtpType(request.getMobile(),OtpType.MOBILE);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("User has been registered successfully")
                .build();
    }

    @Override
    public ApiResponseDto<?> login(LoginRequestDto request) {
        User user=userRepository.findByEmail(request.getEmail()).orElse(null);
        if(user==null){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(401)
                    .message("Invalid email or password")
                    .build();
        }

        if(!passwordEncoder.matches(request.getPassword(),user.getPassword())){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(401)
                    .message("Invalid email or password")
                    .build();
        }

        String token=jwtUtils.generateToken(user.getEmail(),user.getId());

        LoginResponseDTO response=LoginResponseDTO.builder()
                .id(user.getId())
                .mobile(user.getMobile())
                .email(user.getEmail())
                .profileImage(user.getProfileImage())
                .name(user.getName())
                .token(token)
                .build();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Login Successful")
                .data(response)
                .build();
    }

    @Override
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
           user=User.builder()
                   .name(name!=null?name:"Google User")
                   .email(email)
                   .profileImage(picture)
                   .authProvider(AuthProvider.GOOGLE)
                   .providerId(googleId)
                   .emailVerified(true)
                   .mobileVerified(true)
                   .active(true)
                   .build();
           userRepository.save(user);
        }else if(user.getAuthProvider()==AuthProvider.LOCAL){
            user.setAuthProvider(AuthProvider.GOOGLE);
            user.setProviderId(googleId);
            user.setEmailVerified(true);
            userRepository.save(user);
        }

        ApiResponseDto<?> response=ApiResponseDto.builder()
                .success(true)
                .message(isNewUser?"Account created via Google":"Google Sign-In successful")
                .data(buildLoginResponse(user))
                .build();

        return ResponseEntity.status(isNewUser?HttpStatus.CREATED:HttpStatus.OK).body(response);
    }

    private LoginResponseDTO buildLoginResponse(User user){
        String token=jwtUtils.generateToken(user.getEmail(),user.getId());
        return LoginResponseDTO.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .mobile(user.getMobile())
                .profileImage(user.getProfileImage())
                .token(token)
                .build();
    }


}
