package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserProfileSummaryResponse {
    private Long userId;
    private List<WishlistResponseDTO> wishlist;
    private long wishlistCount;
    private List<CartItemResponse> cart;
    private long cartCount;
}
