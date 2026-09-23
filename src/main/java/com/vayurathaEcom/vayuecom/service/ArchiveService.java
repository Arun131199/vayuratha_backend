package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.LeadType;

import java.util.List;

public interface ArchiveService {
    ApiResponseDto<?> archive(LeadType leadType, List<Long> entityIds, String currentUserEmail);
    ApiResponseDto<?> unarchive(LeadType leadType, Long entityId);
    ApiResponseDto<?> getArchivedIds(LeadType leadType);
}