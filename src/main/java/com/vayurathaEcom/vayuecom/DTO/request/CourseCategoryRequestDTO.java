package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CourseCategoryRequestDTO {
    @NotBlank(message = "Category name is required")
    private String name;
    private String description;
    private String iconUrl;
    private Integer displayOrder;
    private Boolean active;
}
