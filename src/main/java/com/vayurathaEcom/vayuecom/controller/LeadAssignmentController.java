package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.AddRemarkRequest;
import com.vayurathaEcom.vayuecom.DTO.request.AssignLeadRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import com.vayurathaEcom.vayuecom.service.LeadAssignmentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/leads")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class LeadAssignmentController {

    private final LeadAssignmentService service;

    @PatchMapping("/{leadType}/{entityId}/assign")
    public ResponseEntity<ApiResponseDto<?>> assign(
            @PathVariable LeadType leadType,
            @PathVariable Long entityId,
            @RequestBody @Valid AssignLeadRequest request) {
        ApiResponseDto<?> response = service.assignLead(leadType, entityId, request);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PostMapping("/{leadType}/{entityId}/remarks")
    public ResponseEntity<ApiResponseDto<?>> addRemark(
            @PathVariable LeadType leadType,
            @PathVariable Long entityId,
            @RequestBody @Valid AddRemarkRequest request,
            Authentication authentication) {
        ApiResponseDto<?> response = service.addRemark(leadType, entityId, request, authentication.getName());
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/{leadType}/{entityId}/remarks")
    public ResponseEntity<ApiResponseDto<?>> getRemarks(
            @PathVariable LeadType leadType,
            @PathVariable Long entityId) {
        ApiResponseDto<?> response = service.getRemarks(leadType, entityId);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/{leadType}/{entityId}/assignment")
    public ResponseEntity<ApiResponseDto<?>> getAssignment(
            @PathVariable LeadType leadType,
            @PathVariable Long entityId) {
        ApiResponseDto<?> response = service.getAssignment(leadType, entityId);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/{leadType}/assignments")
    public ResponseEntity<ApiResponseDto<?>> getAllAssignments(@PathVariable LeadType leadType) {
        ApiResponseDto<?> response = service.getAllAssignments(leadType);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping("/{leadType}/my-leads")
    public ResponseEntity<ApiResponseDto<?>> getMyLeads(
            @PathVariable LeadType leadType,
            Authentication authentication) {
        ApiResponseDto<?> response = service.getMyAssignedLeadIds(leadType, authentication.getName());
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }
}