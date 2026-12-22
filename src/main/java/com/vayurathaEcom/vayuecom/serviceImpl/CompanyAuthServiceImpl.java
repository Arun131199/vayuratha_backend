package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.ChangePasswordRequest;
import com.vayurathaEcom.vayuecom.DTO.request.CompanyLoginRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.CompanyUserCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.CompanyUserUpdateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.CompanyLoginResponseDTO;
import com.vayurathaEcom.vayuecom.DTO.response.CompanyUserResponseDto;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.Role;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.repository.CompanyLoginSessionRepository;
import com.vayurathaEcom.vayuecom.repository.CompanyTrustedDeviceRepository;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.RoleRepository;
import com.vayurathaEcom.vayuecom.security.JwtUtils;
import com.vayurathaEcom.vayuecom.service.CompanyAuthService;
import com.vayurathaEcom.vayuecom.service.OtpService;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CompanyAuthServiceImpl implements CompanyAuthService {
    private final CompanyUserRepository companyUserRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final OtpService otpService;
    private final com.vayurathaEcom.vayuecom.security.LoginAttemptGuard loginAttempts;
    private final CompanyTrustedDeviceRepository trustedDeviceRepository;
    private final CompanyLoginSessionRepository loginSessionRepository;

    @Override
    public ApiResponseDto<?> login(CompanyLoginRequestDto request) {
        CompanyUser user = companyUserRepository.findByEmail(request.getEmail()).orElse(null);

        loginAttempts.check("company", request.getEmail());
        if (user == null || !user.getActive()) {
            loginAttempts.failed("company", request.getEmail());
            return ApiResponseDto.builder().success(false).statusCode(401)
                    .message("Invalid email or password").build();
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            loginAttempts.failed("company", request.getEmail());
            return ApiResponseDto.builder().success(false).statusCode(401)
                    .message("Invalid email or password").build();
        }

        loginAttempts.succeeded("company", request.getEmail());

        // === 2FA device check ===
        if (Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            String deviceId = request.getDeviceId();
            boolean isTrustedDevice = deviceId != null && trustedDeviceRepository
                    .findByCompanyUser_IdAndDeviceId(user.getId(), deviceId)
                    .isPresent();

            if (!isTrustedDevice) {
                otpService.sendOtp(user.getEmail(), com.vayurathaEcom.vayuecom.enums.OtpType.TWO_FACTOR_LOGIN);
                return ApiResponseDto.builder()
                        .success(true).statusCode(200)
                        .message("Verification code sent to your email")
                        .data(java.util.Map.of("requiresOtp", true, "email", user.getEmail()))
                        .build();
            }

            // trusted device — update last used
            var trusted = trustedDeviceRepository.findByCompanyUser_IdAndDeviceId(user.getId(), deviceId).get();
            trusted.setLastUsedAt(java.time.LocalDateTime.now());
            trustedDeviceRepository.save(trusted);
        }

        return buildLoginSuccessResponse(user);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ApiResponseDto<?> verifyDeviceLogin(com.vayurathaEcom.vayuecom.DTO.request.VerifyDeviceLoginRequest request) {
        CompanyUser user = companyUserRepository.findByEmail(request.getEmail()).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getActive())) {
            return ApiResponseDto.builder().success(false).statusCode(400).message("Invalid or expired code").build();
        }

        var verifyRequest = com.vayurathaEcom.vayuecom.DTO.request.OtpVerifyRequestDto.builder()
                .identifier(request.getEmail())
                .otp(request.getOtp())
                .otpType(com.vayurathaEcom.vayuecom.enums.OtpType.TWO_FACTOR_LOGIN)
                .build();

        ApiResponseDto<?> otpResult = otpService.verifyOtp(verifyRequest);
        if (!Boolean.TRUE.equals(otpResult.isSuccess())) {
            return ApiResponseDto.builder().success(false).statusCode(400)
                    .message(otpResult.getMessage() != null ? otpResult.getMessage() : "Invalid or expired code")
                    .build();
        }

        otpService.consume(request.getEmail(), com.vayurathaEcom.vayuecom.enums.OtpType.TWO_FACTOR_LOGIN);

        // mark device as trusted
        var device = com.vayurathaEcom.vayuecom.enitity.CompanyTrustedDevice.builder()
                .companyUser(user)
                .deviceId(request.getDeviceId())
                .createdAt(java.time.LocalDateTime.now())
                .lastUsedAt(java.time.LocalDateTime.now())
                .build();
        trustedDeviceRepository.save(device);

        return buildLoginSuccessResponse(user);
    }

    private ApiResponseDto<?> buildLoginSuccessResponse(CompanyUser user) {
        user.setIsOnline(true);
        companyUserRepository.save(user);


        loginSessionRepository.findFirstByCompanyUser_IdAndLogoutAtIsNullOrderByLoginAtDesc(user.getId())
                .ifPresent(staleSession -> {
                    staleSession.setLogoutAt(java.time.LocalDateTime.now());
                    loginSessionRepository.save(staleSession);
                });

        var session = com.vayurathaEcom.vayuecom.enitity.CompanyLoginSession.builder()
                .companyUser(user)
                .loginAt(java.time.LocalDateTime.now())
                .build();
        loginSessionRepository.save(session);

        Set<Permission> effectivePermissions = new java.util.LinkedHashSet<>();
        if (user.getRole() != null && user.getRole().getPermissions() != null) {
            effectivePermissions.addAll(user.getRole().getPermissions());
        }
        if (user.getCustomPermissions() != null && !user.getCustomPermissions().isEmpty()) {
            effectivePermissions.addAll(user.getCustomPermissions());
        }

        String token = jwtUtils.generateCompanyToken(user.getEmail(), user.getId(), user.getRole().getName(), effectivePermissions);

        CompanyLoginResponseDTO response = CompanyLoginResponseDTO.builder()
                .id(user.getId()).name(user.getName()).email(user.getEmail())
                .role(user.getRole().getName()).permissions(effectivePermissions)
                .token(token).build();

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Login successful")
                .data(response)
                .build();
    }

    @Override
    public ApiResponseDto<?> createCompanyUser(CompanyUserCreateRequestDto request) {
        if (companyUserRepository.findByEmail(request.getEmail()).isPresent()) {
            return ApiResponseDto.builder().success(false).statusCode(409)
                    .message("Email already registered").build();
        }

        Role role = roleRepository.findById(request.getRoleId()).orElse(null);
        if (role == null) {
            return ApiResponseDto.builder().success(false).statusCode(400)
                    .message("Invalid role selected").build();
        }

        CompanyUser newUser = CompanyUser.builder()
                .name(request.getName()).email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(role).active(true)
                .customPermissions(request.getPermissions())
                .build();
        companyUserRepository.save(newUser);

        return ApiResponseDto.builder().success(true).statusCode(201)
                .message("Company user created successfully").build();
    }

    @Override
    public ApiResponseDto<?> getAllCompanyUsers() {
        List<CompanyUser> users = companyUserRepository.findAll().stream()
                .filter(u -> !Boolean.TRUE.equals(u.getArchived()))
                .sorted(java.util.Comparator.comparing(CompanyUser::getId))
                .toList();
        List<CompanyUserResponseDto> response = users.stream()
                .map(this::toCompanyUserResponse)
                .toList();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Company users fetched successfully")
                .data(response)
                .build();
    }

    @Override
    public ApiResponseDto<?> getArchivedCompanyUsers() {
        List<CompanyUserResponseDto> response = companyUserRepository.findAll().stream()
                .filter(u -> Boolean.TRUE.equals(u.getArchived()))
                .sorted(java.util.Comparator.comparing(CompanyUser::getId))
                .map(this::toCompanyUserResponse)
                .toList();
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Archived users: " + response.size())
                .data(response)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> archiveCompanyUser(Long id, String currentUserEmail) {
        CompanyUser user = companyUserRepository.findById(id).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("User not found").build();
        }
        if (user.getEmail() != null && user.getEmail().equalsIgnoreCase(currentUserEmail)) {
            return ApiResponseDto.builder().success(false).statusCode(400)
                    .message("You cannot archive your own account").build();
        }
        // archived users can no longer sign in
        user.setArchived(true);
        user.setActive(false);
        companyUserRepository.save(user);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("User '" + user.getName() + "' archived")
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> restoreCompanyUser(Long id) {
        CompanyUser user = companyUserRepository.findById(id).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("User not found").build();
        }
        user.setArchived(false);
        user.setActive(true);
        companyUserRepository.save(user);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("User '" + user.getName() + "' restored")
                .data(toCompanyUserResponse(user))
                .build();
    }

    @Override
    public ApiResponseDto<?> getCompanyUserById(Long id) {
        CompanyUser user = companyUserRepository.findById(id).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("User not found").build();
        }
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("User fetched successfully")
                .data(toCompanyUserResponse(user))
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateCompanyUser(Long id, CompanyUserUpdateRequestDto request) {
        CompanyUser user = companyUserRepository.findById(id).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("User not found").build();
        }

        if (request.getName() != null) {
            user.setName(request.getName());
        }
        if (request.getRoleId() != null) {
            Role role = roleRepository.findById(request.getRoleId()).orElse(null);
            if (role == null) {
                return ApiResponseDto.builder().success(false).statusCode(404).message("Role not found").build();
            }
            user.setRole(role);
        }
        if (request.getActive() != null) {
            user.setActive(request.getActive());
        }
        if (request.getPermissions() != null) {
            user.setCustomPermissions(request.getPermissions());
        }

        companyUserRepository.save(user);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Company user updated successfully")
                .data(toCompanyUserResponse(user))
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteCompanyUser(Long id) {
        CompanyUser user = companyUserRepository.findById(id).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("User not found").build();
        }
        companyUserRepository.delete(user);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Company user deleted successfully")
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> changePassword(String currentUserEmail, ChangePasswordRequest request) {
        CompanyUser user = companyUserRepository.findByEmail(currentUserEmail).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("User not found").build();
        }

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            return ApiResponseDto.builder().success(false).statusCode(400).message("Current password is incorrect").build();
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        companyUserRepository.save(user);

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Password updated successfully")
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> toggleTwoFactor(String currentUserEmail, boolean enabled, String otp) {
        CompanyUser user = companyUserRepository.findByEmail(currentUserEmail).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("User not found").build();
        }

        if (enabled) {
            // Enabling requires a verified OTP
            var verifyRequest = com.vayurathaEcom.vayuecom.DTO.request.OtpVerifyRequestDto.builder()
                    .identifier(currentUserEmail)
                    .otp(otp)
                    .otpType(com.vayurathaEcom.vayuecom.enums.OtpType.TWO_FACTOR_SETUP)
                    .build();

            ApiResponseDto<?> otpResult = otpService.verifyOtp(verifyRequest);
            if (!Boolean.TRUE.equals(otpResult.isSuccess())) {
                return ApiResponseDto.builder()
                        .success(false).statusCode(400)
                        .message(otpResult.getMessage() != null ? otpResult.getMessage() : "Invalid or expired OTP")
                        .build();
            }
        }

        otpService.consume(currentUserEmail, com.vayurathaEcom.vayuecom.enums.OtpType.TWO_FACTOR_SETUP);
        user.setTwoFactorEnabled(enabled);
        companyUserRepository.save(user);

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Two-Factor Authentication " + (enabled ? "enabled" : "disabled") + " successfully")
                .data(java.util.Map.of("twoFactorEnabled", enabled))
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> logout(String currentUserEmail) {
        CompanyUser user = companyUserRepository.findByEmail(currentUserEmail).orElse(null);
        if (user != null) {
            user.setIsOnline(false);
            companyUserRepository.save(user);

            // NEW — close the open session
            loginSessionRepository.findFirstByCompanyUser_IdAndLogoutAtIsNullOrderByLoginAtDesc(user.getId())
                    .ifPresent(session -> {
                        session.setLogoutAt(java.time.LocalDateTime.now());
                        loginSessionRepository.save(session);
                    });
        }
        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Logged out successfully")
                .build();
    }

    @Override
    public ApiResponseDto<?> getLoginHistory(Long userId) {
        List<com.vayurathaEcom.vayuecom.enitity.CompanyLoginSession> sessions =
                loginSessionRepository.findByCompanyUser_IdOrderByLoginAtDesc(userId);

        List<com.vayurathaEcom.vayuecom.DTO.response.LoginSessionResponse> response = sessions.stream()
                .map(s -> {
                    String duration = "-";
                    if (s.getLogoutAt() != null) {
                        long minutes = java.time.Duration.between(s.getLoginAt(), s.getLogoutAt()).toMinutes();
                        duration = (minutes / 60) + "h " + (minutes % 60) + "m";
                    } else {
                        duration = "Active now";
                    }
                    return com.vayurathaEcom.vayuecom.DTO.response.LoginSessionResponse.builder()
                            .date(s.getLoginAt().toLocalDate())
                            .loginAt(s.getLoginAt())
                            .logoutAt(s.getLogoutAt())
                            .durationText(duration)
                            .build();
                })
                .toList();

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Login history fetched successfully")
                .data(response)
                .build();
    }

    @Override
    public ApiResponseDto<?> getCurrentUser(String currentUserEmail) {
        CompanyUser user = companyUserRepository.findByEmail(currentUserEmail).orElse(null);
        if (user == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("User not found").build();
        }

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Current user fetched successfully")
                .data(java.util.Map.of(
                        "id", user.getId(),
                        "name", user.getName(),
                        "email", user.getEmail(),
                        "role", user.getRole().getName(),
                        "twoFactorEnabled", Boolean.TRUE.equals(user.getTwoFactorEnabled())
                ))
                .build();
    }

    private CompanyUserResponseDto toCompanyUserResponse(CompanyUser user) {
        List<CompanyUserResponseDto.ModulePermissionDto> permissions = new java.util.ArrayList<>();

        Set<Permission> effectivePermissions = new java.util.LinkedHashSet<>();
        if (user.getRole() != null && user.getRole().getPermissions() != null) {
            effectivePermissions.addAll(user.getRole().getPermissions());
        }
        if (user.getCustomPermissions() != null && !user.getCustomPermissions().isEmpty()) {
            effectivePermissions.addAll(user.getCustomPermissions());
        }

        if (!effectivePermissions.isEmpty()) {
            Map<String, CompanyUserResponseDto.ModulePermissionDto> moduleMap = getStringModulePermissionDtoMap(effectivePermissions);

            permissions.addAll(moduleMap.values());
        }

        return CompanyUserResponseDto.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .roleId(user.getRole() != null ? user.getRole().getId() : null)
                .roleName(user.getRole() != null ? user.getRole().getName() : null)
                .active(user.getActive())
                .createdAt(user.getCreatedAt())
                .permissions(permissions)
                .isOnline(Boolean.TRUE.equals(user.getIsOnline()))
                .archived(Boolean.TRUE.equals(user.getArchived()))
                .build();
    }

    private static @NonNull Map<String, CompanyUserResponseDto.ModulePermissionDto> getStringModulePermissionDtoMap(Set<Permission> effectivePermissions) {
        Map<String, CompanyUserResponseDto.ModulePermissionDto> moduleMap = new LinkedHashMap<>();

        for (Permission perm : effectivePermissions) {
            String[] parts = perm.name().split("_");
            String action = parts[parts.length - 1]; // last segment: READ, WRITE, UPDATE, DELETE, IMPORT, EXPORT, VIEW, SEND
            String module = perm.name().substring(0, perm.name().length() - action.length() - 1); // everything before last _ACTION

            CompanyUserResponseDto.ModulePermissionDto dto = moduleMap.computeIfAbsent(module, m ->
                    CompanyUserResponseDto.ModulePermissionDto.builder()
                            .module(m)
                            .canCreate(false)
                            .canRead(false)
                            .canUpdate(false)
                            .canDelete(false)
                            .canImport(false)
                            .canExport(false)
                            .canView(false)
                            .canSend(false)
                            .build());

            switch (action) {
                case "WRITE" -> dto.setCanCreate(true);
                case "READ" -> dto.setCanRead(true);
                // UPDATE used to be folded into canCreate, so the edit form lost it on save
                case "UPDATE" -> dto.setCanUpdate(true);
                case "DELETE" -> dto.setCanDelete(true);
                case "IMPORT" -> dto.setCanImport(true);
                case "EXPORT" -> dto.setCanExport(true);
                case "VIEW" -> dto.setCanView(true);
                case "SEND" -> dto.setCanSend(true);
            }
        }
        return moduleMap;
    }
}
