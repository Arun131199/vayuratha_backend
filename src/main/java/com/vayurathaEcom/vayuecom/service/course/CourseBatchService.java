package com.vayurathaEcom.vayuecom.service.course;

import com.vayurathaEcom.vayuecom.DTO.request.CourseBatchRequests;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface CourseBatchService {
    ApiResponseDto<?> getBatches(Long courseId);
    ApiResponseDto<?> getBatchDetail(Long id);
    ApiResponseDto<?> generateBatches(CourseBatchRequests.GenerateBatches request);
    ApiResponseDto<?> createBatch(CourseBatchRequests.CreateBatch request);
    ApiResponseDto<?> updateSeats(Long id, CourseBatchRequests.UpdateSeats request);
    ApiResponseDto<?> deleteBatch(Long id);
    ApiResponseDto<?> getUnassignedStudents(Long courseId);
    ApiResponseDto<?> searchAssignableStudents(Long courseId, String query);
    ApiResponseDto<?> assignStudent(Long batchId, CourseBatchRequests.AssignStudent request);
    ApiResponseDto<?> removeStudent(Long batchId, CourseBatchRequests.AssignStudent request);
    ApiResponseDto<?> getAvailableSlots(Long courseId);
    ApiResponseDto<?> reserveSlot(String enrollmentId, Long slotId);
    ApiResponseDto<?> verifyPayment(CourseBatchRequests.VerifyPayment request);
    List<Long> findExpiredHoldIds();
    boolean releaseExpiredHold(Long enrollmentDbId);

    @Transactional
    ApiResponseDto<?> createPaymentOrder(String enrollmentId);

    ApiResponseDto<?> createPaymentOrder(String enrollmentId, String couponCode);
}