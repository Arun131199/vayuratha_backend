package com.vayurathaEcom.vayuecom.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class ServiceCategoryDtos {

    public record CreateServiceCategoryRequest(
            @NotBlank(message = "Category name is required")
            @Size(min = 2, max = 100)
            String name,

            @Size(max = 500)
            String description,

            String imageUrl
    ) {
    }

    public record UpdateServiceCategoryRequest(
            @Size(min = 2, max = 100)
            String name,

            @Size(max = 500)
            String description,

            String imageUrl,
            Boolean active
    ) {
    }

    public record ServiceCategoryResponse(
            Long id,
            String name,
            String description,
            String imageUrl,
            Boolean active,
            long serviceCount,
            LocalDateTime createdAt
    ) {
    }
}
