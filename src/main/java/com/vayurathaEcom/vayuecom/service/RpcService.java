package com.vayurathaEcom.vayuecom.service;


import com.vayurathaEcom.vayuecom.DTO.request.*;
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
    /** Null when the enrollment or the document does not exist. */
    byte[] getDocument(Long id, String type);
    ApiResponseDto<?> enrollWithDocuments(RpcRequestDTO request,MultipartFile tenthMarksheet,MultipartFile aadhaarCard,MultipartFile passport, String savedFrom);
    ApiResponseDto<?> assignLead(Long id, AssignLeadRequest request);
    ApiResponseDto<?> addRemark(Long id, AddRemarkRequest request, String currentUserEmail);
    ApiResponseDto<?> getRemarks(Long id);
    ApiResponseDto<?> getMyAssignedLeads(String currentUserEmail);
    /** option: FULL (default), INITIAL or BALANCE. */
    ApiResponseDto<?> createPaymentOrder(String enrollmentId, String option, String couponCode, Long addOnSlotId, Long comboId, Long courseId);

    default ApiResponseDto<?> createPaymentOrder(String enrollmentId, String option) {
        return createPaymentOrder(enrollmentId, option, null, null, null, null);
    }
    ApiResponseDto<?> getMyBookings();
    ApiResponseDto<?> verifyPayment(RpcPaymentVerifyRequest request);
    /** Null: the main RPTO, for app versions from before RPTOs. */
    ApiResponseDto<?> getAvailableSlots(Long rptoId);
    ApiResponseDto<?> selectSlot(String enrollmentId,RpcSlotSelectionRequest request);
}

