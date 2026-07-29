package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UpdateProgressRequest {
    @NotNull(message = "Progress is required")
    @Min(value = 0,
            message = "Progress min 0")
    @Max(value = 100,
            message = "Progress max 100")
    private Integer progressPercent;

}
