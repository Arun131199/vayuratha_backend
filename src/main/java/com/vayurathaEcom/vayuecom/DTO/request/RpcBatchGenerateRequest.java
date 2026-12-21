package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.BatchDay;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class RpcBatchGenerateRequest {
    // Null: the main RPTO
    private Long rptoId;


    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    @NotEmpty(message = "Select at least one batch day")
    private List<BatchDay> days;

    @NotNull(message = "Seats per batch is required")
    @Min(value = 1, message = "Seats per batch must be at least 1")
    @Max(value = 100, message = "Seats per batch cannot exceed 100")
    private Integer maxStudents;
}