package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.CartItemType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CartItemResponse {
    private Long cartItemId;
    private Long itemId;
    private CartItemType itemType;
    private String itemCode;
    private String itemName;
    private String description;
    private String image;
    private BigDecimal unitPrice;
    private Integer quantity;
    private BigDecimal subtotal;
    private LocalDateTime addedAt;
    private LocalDateTime updatedAt;
}
