package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateEnrollmentStatusRequest {
    @NotNull(message = "status is required")
    private EnrollmentStatus status;

    private String remarks;
}
