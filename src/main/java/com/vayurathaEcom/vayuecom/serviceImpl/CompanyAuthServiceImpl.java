package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.CompanyLoginRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.CompanyUserCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.CompanyLoginResponseDTO;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.Role;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.RoleRepository;
import com.vayurathaEcom.vayuecom.security.JwtUtils;
import com.vayurathaEcom.vayuecom.service.CompanyAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CompanyAuthServiceImpl implements CompanyAuthService {
    private final CompanyUserRepository companyUserRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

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

        String token = jwtUtils.generateCompanyToken(
                user.getEmail(), user.getId(), user.getRole().getName(), user.getRole().getPermissions());

        System.out.println("ROLE: " + user.getRole().getName());
        System.out.println("PERMISSIONS: " + user.getRole().getPermissions());

        CompanyLoginResponseDTO response = CompanyLoginResponseDTO.builder()
                .id(user.getId()).name(user.getName()).email(user.getEmail())
                .role(user.getRole().getName()).permissions(user.getRole().getPermissions())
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
                .role(role).active(true).build();

        companyUserRepository.save(newUser);

        return ApiResponseDto.builder().success(true).statusCode(201)
                .message("Company user created successfully").build();
    }
}
