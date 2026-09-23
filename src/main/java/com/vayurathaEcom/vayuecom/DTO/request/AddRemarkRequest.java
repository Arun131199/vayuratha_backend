package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AddRemarkRequest {
    @NotBlank(message = "remark is required")
    private String remark;
}