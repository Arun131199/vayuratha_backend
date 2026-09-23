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
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.RoleRepository;
import com.vayurathaEcom.vayuecom.security.JwtUtils;
import com.vayurathaEcom.vayuecom.service.CompanyAuthService;
import com.vayurathaEcom.vayuecom.service.OtpService;
import lombok.RequiredArgsConstructor;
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

    @Override
    public ApiResponseDto<?> login(CompanyLoginRequestDto request) {
        CompanyUser user = companyUserRepository.findByEmail(request.getEmail()).orElse(null);

        if (user == null || !user.getActive()) {
            return ApiResponseDto.builder().success(false).statusCode(401)
                    .message("Invalid email or password").build();
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            return ApiResponseDto.builder().success(false).statusCode(401)
                    .message("Invalid email or password").build();
        }

        Set<Permission> effectivePermissions = (user.getCustomPermissions() != null && !user.getCustomPermissions().isEmpty())
                ? user.getCustomPermissions()
                : user.getRole().getPermissions();

        String token = jwtUtils.generateCompanyToken(user.getEmail(), user.getId(), user.getRole().getName(), effectivePermissions);

        System.out.println("ROLE: " + user.getRole().getName());
        System.out.println("PERMISSIONS: " + user.getRole().getPermissions());

        CompanyLoginResponseDTO response = CompanyLoginResponseDTO.builder()
                .id(user.getId()).name(user.getName()).email(user.getEmail())
                .role(user.getRole().getName()).permissions(effectivePermissions)
                .token(token).build();
        System.out.println(response);

        return ApiResponseDto.builder().success(true).statusCode(200)
                .message("Login Successful").data(response).build();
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

        user.setTwoFactorEnabled(enabled);
        companyUserRepository.save(user);

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Two-Factor Authentication " + (enabled ? "enabled" : "disabled") + " successfully")
                .data(java.util.Map.of("twoFactorEnabled", enabled))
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

        Set<Permission> effectivePermissions = (user.getCustomPermissions() != null && !user.getCustomPermissions().isEmpty())
                ? user.getCustomPermissions()
                : (user.getRole() != null ? user.getRole().getPermissions() : java.util.Set.of());

        if (!effectivePermissions.isEmpty()) {
            Map<String, CompanyUserResponseDto.ModulePermissionDto> moduleMap = new LinkedHashMap<>();

            for (Permission perm : effectivePermissions) {
                String[] parts = perm.name().split("_");
                String action = parts[parts.length - 1]; // last segment: READ, WRITE, UPDATE, DELETE, IMPORT, EXPORT
                String module = perm.name().substring(0, perm.name().length() - action.length() - 1); // everything before last _ACTION

                CompanyUserResponseDto.ModulePermissionDto dto = moduleMap.computeIfAbsent(module, m ->
                        CompanyUserResponseDto.ModulePermissionDto.builder()
                                .module(m)
                                .canCreate(false)
                                .canRead(false)
                                .canDelete(false)
                                .canImport(false)
                                .canExport(false)
                                .build());

                switch (action) {
                    case "WRITE" -> dto.setCanCreate(true);
                    case "READ" -> dto.setCanRead(true);
                    case "UPDATE" -> dto.setCanCreate(true);
                    case "DELETE" -> dto.setCanDelete(true);
                    case "IMPORT" -> dto.setCanImport(true);
                    case "EXPORT" -> dto.setCanExport(true);
                }
            }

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
                .build();
    }
}
