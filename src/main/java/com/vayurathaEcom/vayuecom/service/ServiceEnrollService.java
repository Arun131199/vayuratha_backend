package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.ServiceEnrollmentRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.ServiceEnrollmentSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.request.UpdateServiceEnrollmentStatusRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.ServiceEnrollment;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;

public interface ServiceEnrollService {
    ApiResponseDto<?> enroll(ServiceEnrollmentRequestDto dto);
    ApiResponseDto<?> getAll();
    ApiResponseDto<?> getById(Long id);
    ApiResponseDto<?> search(ServiceEnrollmentSearchRequest request);
    ApiResponseDto<?> updateStatus(
            Long id,
            UpdateServiceEnrollmentStatusRequest request
    );
    ByteArrayInputStream export(ServiceEnrollmentSearchRequest request);
    ImportResult<ServiceEnrollment> importFile(MultipartFile file);
}
