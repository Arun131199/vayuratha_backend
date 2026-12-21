package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ProductResponse {
    private Long id;
    private String productId;
    private String productName;
    private String description;
    private BigDecimal price;
    private BigDecimal discountPrice;
    private Integer stock;
    private boolean inStock;
    private String category;
    private String brand;
    private String mainImage;
    private List<String> images;
    private String videoUrl;
    private List<String> highlights;
    private Map<String, String> specifications;
    private boolean isFeatured;
    /** False: archived, customers can't see it. */
    private boolean active;
    private Double averageRating;
    private Integer totalReviews;
    private Integer totalSold;
    private LocalDateTime createdAt;
    private boolean isWishlisted;
    private boolean isInCart;
    private Integer odooProductId;
    private boolean isNewArrival;
    private LocalDateTime arrivedAt;
    private LocalDateTime newArrivalUntil;
}