package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchAssignRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchCreateRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchGenerateRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchSeatsUpdateRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.RpcBatchService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/rpc/batches")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class RpcBatchController {

    private final RpcBatchService service;

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAllBatches(@RequestParam(required = false) Long rptoId) {
        ApiResponseDto<?> res = service.getAllBatches(rptoId);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @GetMapping("/unassigned")
    public ResponseEntity<ApiResponseDto<?>> getUnassignedStudents() {
        ApiResponseDto<?> res = service.getUnassignedStudents();
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @GetMapping("/students/search")
    public ResponseEntity<ApiResponseDto<?>> searchAssignableStudents(@RequestParam(defaultValue = "") String q) {
        ApiResponseDto<?> res = service.searchAssignableStudents(q);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getBatchDetail(@PathVariable Long id) {
        ApiResponseDto<?> res = service.getBatchDetail(id);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PostMapping("/generate")
    public ResponseEntity<ApiResponseDto<?>> generateBatches(@RequestBody @Valid RpcBatchGenerateRequest request) {
        ApiResponseDto<?> res = service.generateBatches(request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> createBatch(@RequestBody @Valid RpcBatchCreateRequest request) {
        ApiResponseDto<?> res = service.createBatch(request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PatchMapping("/{id}/seats")
    public ResponseEntity<ApiResponseDto<?>> updateSeats(
            @PathVariable Long id,
            @RequestBody @Valid RpcBatchSeatsUpdateRequest request) {
        ApiResponseDto<?> res = service.updateSeats(id, request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PatchMapping("/{id}/assign")
    public ResponseEntity<ApiResponseDto<?>> assignStudent(
            @PathVariable Long id,
            @RequestBody @Valid RpcBatchAssignRequest request) {
        ApiResponseDto<?> res = service.assignStudent(id, request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @PatchMapping("/{id}/remove")
    public ResponseEntity<ApiResponseDto<?>> removeStudent(
            @PathVariable Long id,
            @RequestBody @Valid RpcBatchAssignRequest request) {
        ApiResponseDto<?> res = service.removeStudent(id, request);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> deleteBatch(@PathVariable Long id) {
        ApiResponseDto<?> res = service.deleteBatch(id);
        return ResponseEntity.status(res.getStatusCode()).body(res);
    }
}