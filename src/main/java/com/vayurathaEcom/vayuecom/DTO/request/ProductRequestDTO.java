package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ProductRequestDTO {
    @NotBlank(message = "Product name required")
    private String productName;

    @NotBlank(message = "Description required")
    private String description;

    @NotNull(message = "Price required")
    @DecimalMin(value = "0.0", message = "Price must be positive")
    private BigDecimal price;

    private BigDecimal discountPrice;

    @NotNull(message = "Stock required")
    @Min(value = 0, message = "Stock min 0")
    private Integer stock;

    @NotBlank(message = "Category required")
    private String category;

    @NotBlank(message = "Brand required")
    private String brand;

    @NotBlank(message = "Highlights required")
    private List<String> highlights;

    private Map<String, String> specifications;
    private boolean isFeatured;

    private boolean isNewArrival;

    /** Edit only: delete the saved video. Ignored when a new video is uploaded. */
    private Boolean removeVideo;

    /**
     * Edit only: addresses of saved additional images to delete. When sent (even empty), new images are added
     * to the ones that stay. When missing (older dashboard), new images replace all saved ones.
     */
    private List<String> removeImages;

    @Builder.Default
    private Integer newArrivalDays = 30;

}