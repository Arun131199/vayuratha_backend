package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignLeadRequest {
    @NotNull(message = "employeeId is required")
    private Long employeeId;
}