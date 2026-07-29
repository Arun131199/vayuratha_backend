package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UpdateStockRequest {
    @NotNull(message = "Stock required")
    @Min(value = 0,message = "Stock min 0")
    private Integer stock;
}
