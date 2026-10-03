package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RpcBatchAssignRequest {

    // Primary key (id) of the rpc_enrollment row
    @NotNull(message = "Student is required")
    private Long rpcEnrollId;
}