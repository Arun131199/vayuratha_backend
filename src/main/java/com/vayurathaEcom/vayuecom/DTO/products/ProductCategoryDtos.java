package com.vayurathaEcom.vayuecom.DTO.products;

import java.time.LocalDateTime;

public final class ProductCategoryDtos {
    private ProductCategoryDtos() {}
    public record ProductCategoryRequest(
            String name,
            String description,
            String icon,
            Integer displayOrder,
            Boolean active,
            Boolean removeImage
    ) {}

    public record ProductCategoryResponse(
            Long id,
            String code,
            String name,
            String description,
            String imageUrl,
            String icon,
            Integer displayOrder,
            Boolean active,
            long productCount,
            LocalDateTime createdAt
    ) {}
}
