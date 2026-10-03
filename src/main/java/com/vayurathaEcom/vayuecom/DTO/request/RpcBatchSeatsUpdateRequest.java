package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RpcBatchSeatsUpdateRequest {

    @NotNull(message = "Seats per batch is required")
    @Min(value = 1, message = "Seats per batch must be at least 1")
    @Max(value = 100, message = "Seats per batch cannot exceed 100")
    private Integer maxStudents;
}