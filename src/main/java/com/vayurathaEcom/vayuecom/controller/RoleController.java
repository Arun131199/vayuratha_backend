package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.RoleCreateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.RoleUpdateRequestDto;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.RoleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/admin/roles")
@RequiredArgsConstructor
public class RoleController {
    private final RoleService roleService;

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> createRole(@Valid @RequestBody RoleCreateRequestDto request) {
        return toResponseEntity(roleService.createRole(request));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAllRoles() {
        return toResponseEntity(roleService.getAllRoles());
    }

    @GetMapping("/archived")
    public ResponseEntity<ApiResponseDto<?>> getArchivedRoles() {
        return toResponseEntity(roleService.getArchivedRoles());
    }

    private ResponseEntity<ApiResponseDto<?>> toResponseEntity(ApiResponseDto<?> response) {
        HttpStatus status = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> updateRole(@PathVariable Long id, @RequestBody RoleUpdateRequestDto request) {
        return toResponseEntity(roleService.updateRole(id, request));
    }

    @PatchMapping("/{id}/archive")
    public ResponseEntity<ApiResponseDto<?>> archiveRole(@PathVariable Long id) {
        return toResponseEntity(roleService.archiveRole(id));
    }

    @PatchMapping("/{id}/restore")
    public ResponseEntity<ApiResponseDto<?>> restoreRole(@PathVariable Long id) {
        return toResponseEntity(roleService.restoreRole(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> deleteRole(@PathVariable Long id) {
        return toResponseEntity(roleService.deleteRole(id));
    }
}
