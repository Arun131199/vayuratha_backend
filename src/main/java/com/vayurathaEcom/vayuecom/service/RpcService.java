package com.vayurathaEcom.vayuecom.service;


import com.vayurathaEcom.vayuecom.DTO.request.EnrollmentSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcFilterRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.UpdateEnrollmentStatusRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;

public interface RpcService {
    ApiResponseDto<?> enroll(RpcRequestDTO requestDTO);
    ApiResponseDto<?> getAllEnrollments();
    ApiResponseDto<?> updateEnrollmentStatus(Long id, UpdateEnrollmentStatusRequest request);
    ApiResponseDto<?> searchEnrollments(EnrollmentSearchRequest request);
    ByteArrayInputStream exportEnrollments(EnrollmentSearchRequest request);
    ImportResult<RpcEnroll> importEnrollments(MultipartFile file);
    ApiResponseDto<?> getEnrollmentById(Long id);

}
