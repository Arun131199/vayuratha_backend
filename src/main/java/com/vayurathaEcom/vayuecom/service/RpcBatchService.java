package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchAssignRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchCreateRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchGenerateRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcBatchSeatsUpdateRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

import java.util.List;

public interface RpcBatchService {

    // ----- admin dashboard -----
    ApiResponseDto<?> getAllBatches(Long rptoId);
    ApiResponseDto<?> getBatchDetail(Long id);
    ApiResponseDto<?> generateBatches(RpcBatchGenerateRequest request);
    ApiResponseDto<?> createBatch(RpcBatchCreateRequest request);
    ApiResponseDto<?> updateSeats(Long id, RpcBatchSeatsUpdateRequest request);
    ApiResponseDto<?> deleteBatch(Long id);
    ApiResponseDto<?> getUnassignedStudents();
    ApiResponseDto<?> searchAssignableStudents(String query);
    ApiResponseDto<?> assignStudent(Long batchId, RpcBatchAssignRequest request);
    ApiResponseDto<?> removeStudent(Long batchId, RpcBatchAssignRequest request);

    // ----- mobile app (slot first, then payment) -----
    ApiResponseDto<?> reserveSlotForStudent(String enrollmentId, Long slotId);

    // ----- hold clean-up (used by RpcSlotHoldScheduler) -----
    List<Long> findExpiredHoldIds();
    boolean releaseExpiredHold(Long rpcEnrollId);
}