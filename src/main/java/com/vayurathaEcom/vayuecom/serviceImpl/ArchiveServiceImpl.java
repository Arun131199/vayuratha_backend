package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.ArchivedRecord;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import com.vayurathaEcom.vayuecom.repository.ArchivedRecordRepository;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.service.ArchiveService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ArchiveServiceImpl implements ArchiveService {

    private final ArchivedRecordRepository archivedRecordRepository;
    private final CompanyUserRepository companyUserRepository;

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ApiResponseDto<?> archive(LeadType leadType, List<Long> entityIds, String currentUserEmail) {
        CompanyUser employee = companyUserRepository.findByEmail(currentUserEmail).orElse(null);

        for (Long entityId : entityIds) {
            if (archivedRecordRepository.findByLeadTypeAndEntityId(leadType, entityId).isPresent()) {
                continue; // already archived
            }
            ArchivedRecord record = ArchivedRecord.builder()
                    .leadType(leadType)
                    .entityId(entityId)
                    .archivedAt(LocalDateTime.now())
                    .archivedBy(employee)
                    .build();
            archivedRecordRepository.save(record);
        }

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message(entityIds.size() + " record(s) archived successfully")
                .build();
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ApiResponseDto<?> unarchive(LeadType leadType, Long entityId) {
        archivedRecordRepository.deleteByLeadTypeAndEntityId(leadType, entityId);
        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Record restored successfully")
                .build();
    }

    @Override
    public ApiResponseDto<?> getArchivedIds(LeadType leadType) {
        List<Long> ids = archivedRecordRepository.findByLeadType(leadType)
                .stream().map(ArchivedRecord::getEntityId).toList();

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Archived IDs fetched successfully")
                .data(ids)
                .build();
    }
}