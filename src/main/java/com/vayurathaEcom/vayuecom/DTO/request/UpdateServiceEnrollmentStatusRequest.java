package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UpdateServiceEnrollmentStatusRequest {
    @NotNull(message = "Status is required")
    private EnrollmentStatus status;
    private String remarks;
}
