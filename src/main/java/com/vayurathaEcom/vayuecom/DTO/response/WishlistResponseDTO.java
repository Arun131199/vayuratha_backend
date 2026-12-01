package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.WishlistItemType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class WishlistResponseDTO {
    private Long id;
    private Long itemId;
    private WishlistItemType itemType;
    private String itemCode;
    private String itemName;
    private String description;
    private String image;
    private BigDecimal price;
    private BigDecimal discountPrice;
    private String category;
    private String brand;
    private List<String> highlights;
    private LocalDateTime addedAt;
}
