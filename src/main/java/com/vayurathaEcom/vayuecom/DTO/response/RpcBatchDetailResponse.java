package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcBatchDetailResponse {

    private RpcBatchResponse batch;

    private List<RpcBatchStudentResponse> students;
}