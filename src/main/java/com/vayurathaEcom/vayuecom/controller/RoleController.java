package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.RoleCreateRequestDto;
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

    private ResponseEntity<ApiResponseDto<?>> toResponseEntity(ApiResponseDto<?> response) {
        HttpStatus status = HttpStatus.resolve(response.getStatusCode() != null ? response.getStatusCode() : 200);
        return ResponseEntity.status(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
