package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import com.vayurathaEcom.vayuecom.service.ArchiveService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/archive")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class ArchiveController {

    private final ArchiveService archiveService;

    @PatchMapping("/{leadType}")
    public ResponseEntity<ApiResponseDto<?>> archive(
            @PathVariable LeadType leadType,
            @RequestBody Map<String, List<Long>> body,
            Authentication authentication) {
        List<Long> entityIds = body.getOrDefault("entityIds", List.of());
        ApiResponseDto<?> response = archiveService.archive(leadType, entityIds, authentication.getName());
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PatchMapping("/{leadType}/{entityId}/restore")
    public ResponseEntity<ApiResponseDto<?>> restore(
            @PathVariable LeadType leadType,
            @PathVariable Long entityId) {
        ApiResponseDto<?> response = archiveService.unarchive(leadType, entityId);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/{leadType}")
    public ResponseEntity<ApiResponseDto<?>> getArchived(@PathVariable LeadType leadType) {
        ApiResponseDto<?> response = archiveService.getArchivedIds(leadType);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }
}