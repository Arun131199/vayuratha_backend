package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ProductReviewRequest {
    @NotNull(message = "User ID required")
    private Long userId;

    @NotBlank(message = "User name required")
    private String userName;

    private String userEmail;

    @NotNull(message = "Rating required")
    @Min(value = 1, message = "Rating min 1")
    @Max(value = 5, message = "Rating max 5")
    private Integer rating;

    private String review;
}
