package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.RoleCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.RoleUpdateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.RoleResponseDto;
import com.vayurathaEcom.vayuecom.enitity.Role;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.RoleRepository;
import com.vayurathaEcom.vayuecom.service.RoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {
    private final RoleRepository roleRepository;
    private final CompanyUserRepository companyUserRepository;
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
                .filter(role -> !Boolean.TRUE.equals(role.getArchived()))
                .sorted(java.util.Comparator.comparing(Role::getId))
                .map(this::toRoleResponse)
                .toList();

        return ApiResponseDto.builder().success(true).statusCode(200)
                .message("Roles fetched successfully").data(roles).build();
    }

    @Override
    public ApiResponseDto<?> getArchivedRoles() {
        List<RoleResponseDto> roles = roleRepository.findAll().stream()
                .filter(role -> Boolean.TRUE.equals(role.getArchived()))
                .sorted(java.util.Comparator.comparing(Role::getId))
                .map(this::toRoleResponse)
                .toList();

        return ApiResponseDto.builder().success(true).statusCode(200)
                .message("Archived roles: " + roles.size()).data(roles).build();
    }

    private RoleResponseDto toRoleResponse(Role role) {
        return RoleResponseDto.builder()
                .id(role.getId())
                .name(role.getName())
                .permissions(role.getPermissions())
                .archived(Boolean.TRUE.equals(role.getArchived()))
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateRole(Long id, RoleUpdateRequestDto request) {
        Role role = roleRepository.findById(id).orElse(null);
        if (role == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Role not found").build();
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            role.setName(request.getName());
        }
        if (request.getPermissions() != null) {
            role.setPermissions(request.getPermissions());
        }

        roleRepository.save(role);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Role updated successfully")
                .data(role)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> archiveRole(Long id) {
        Role role = roleRepository.findById(id).orElse(null);
        if (role == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Role not found").build();
        }
        role.setArchived(true);
        roleRepository.save(role);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Role archived successfully")
                .data(role)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> restoreRole(Long id) {
        Role role = roleRepository.findById(id).orElse(null);
        if (role == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Role not found").build();
        }
        role.setArchived(false);
        roleRepository.save(role);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Role restored successfully")
                .data(role)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteRole(Long id) {
        Role role = roleRepository.findById(id).orElse(null);
        if (role == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Role not found").build();
        }

        if (companyUserRepository.existsByRoleId(id)) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(409)
                    .message("Cannot delete role — it is currently assigned to one or more users")
                    .build();
        }

        roleRepository.delete(role);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Role deleted successfully")
                .build();
    }
}
