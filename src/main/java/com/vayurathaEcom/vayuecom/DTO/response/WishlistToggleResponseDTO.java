package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.WishlistItemType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class WishlistToggleResponseDTO {
    private boolean wishlisted;
    private Long itemId;
    private WishlistItemType itemType;
    private String itemName;
    private String message;
    private long totalWishlistCount;
}


