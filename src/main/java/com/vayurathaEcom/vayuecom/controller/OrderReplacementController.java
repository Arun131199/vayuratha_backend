package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.ReplacementStatus;
import com.vayurathaEcom.vayuecom.service.OrderReplacementService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/products/replacements")
@RequiredArgsConstructor
public class OrderReplacementController {

    private final OrderReplacementService replacementService;

    @PostMapping(value = "/{orderId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> create(
            @PathVariable Long orderId,
            @RequestParam Long userId,
            @RequestParam String reason,
            @RequestPart(value = "images", required = false) List<MultipartFile> images) {
        ApiResponseDto<?> response = replacementService.createReplacement(orderId, userId, reason, images);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getMyReplacements(@PathVariable Long userId) {
        return ResponseEntity.ok(replacementService.getMyReplacements(userId));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll() {
        return ResponseEntity.ok(replacementService.getAllReplacements());
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponseDto<?>> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        ReplacementStatus status = com.vayurathaEcom.vayuecom.util.EnumParams.require(ReplacementStatus.class, body.get("status"), "status");
        String notes = body.get("adminNotes");
        return ResponseEntity.ok(replacementService.updateStatus(id, status, notes));
    }
}