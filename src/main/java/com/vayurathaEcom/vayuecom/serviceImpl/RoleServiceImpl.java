package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.RoleCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.RoleResponseDto;
import com.vayurathaEcom.vayuecom.enitity.Role;
import com.vayurathaEcom.vayuecom.repository.RoleRepository;
import com.vayurathaEcom.vayuecom.service.RoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {
    private final RoleRepository roleRepository;
    @Override
    public ApiResponseDto<?> createRole(RoleCreateRequestDto request) {
        if (roleRepository.findByName(request.getName()).isPresent()) {
            return ApiResponseDto.builder().success(false).statusCode(409)
                    .message("Role with this name already exists").build();
        }

        Role role = Role.builder().name(request.getName()).permissions(request.getPermissions()).build();
        Role saved = roleRepository.save(role);

        RoleResponseDto response = RoleResponseDto.builder()
                .id(saved.getId()).name(saved.getName()).permissions(saved.getPermissions()).build();

        return ApiResponseDto.builder().success(true).statusCode(201)
                .message("Role created successfully").data(response).build();
    }

    @Override
    public ApiResponseDto<?> getAllRoles() {
        List<RoleResponseDto> roles = roleRepository.findAll().stream()
                .map(role -> RoleResponseDto.builder()
                        .id(role.getId()).name(role.getName()).permissions(role.getPermissions()).build())
                .toList();

        return ApiResponseDto.builder().success(true).statusCode(200)
                .message("Roles fetched successfully").data(roles).build();
    }
}
