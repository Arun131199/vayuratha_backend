package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.RpcMarkPaidRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcWalkInRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.RpcWalkInService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/rpc/batches")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class RpcWalkInController {

    private final RpcWalkInService service;

    @PostMapping("/{id}/walk-in")
    public ResponseEntity<ApiResponseDto<?>> addWalkInStudent(
            @PathVariable Long id,
            @RequestBody @Valid RpcWalkInRequest request) {
        ApiResponseDto<?> res = service.addWalkInStudent(id, request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PatchMapping("/{id}/mark-paid")
    public ResponseEntity<ApiResponseDto<?>> markPaid(
            @PathVariable Long id,
            @RequestBody @Valid RpcMarkPaidRequest request) {
        ApiResponseDto<?> res = service.markPaid(id, request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }
}