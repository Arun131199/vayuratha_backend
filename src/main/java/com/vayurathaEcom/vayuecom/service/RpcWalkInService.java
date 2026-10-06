package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.RpcMarkPaidRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcWalkInRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

public interface RpcWalkInService {
    ApiResponseDto<?> addWalkInStudent(Long batchId, RpcWalkInRequest request);
    ApiResponseDto<?> markPaid(Long batchId, RpcMarkPaidRequest request);
}