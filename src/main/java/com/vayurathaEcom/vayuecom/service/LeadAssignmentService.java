package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.AddRemarkRequest;
import com.vayurathaEcom.vayuecom.DTO.request.AssignLeadRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.LeadType;

public interface LeadAssignmentService {
    ApiResponseDto<?> assignLead(LeadType leadType, Long entityId, AssignLeadRequest request);
    ApiResponseDto<?> addRemark(LeadType leadType, Long entityId, AddRemarkRequest request, String currentUserEmail);
    ApiResponseDto<?> getRemarks(LeadType leadType, Long entityId);
    ApiResponseDto<?> getAssignment(LeadType leadType, Long entityId);
    ApiResponseDto<?> getAllAssignments(LeadType leadType);
    ApiResponseDto<?> getMyAssignedLeadIds(LeadType leadType, String currentUserEmail);
}