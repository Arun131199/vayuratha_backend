package com.vayurathaEcom.vayuecom.DTO.response;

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
    private String message;
    private Long serviceId;
    private String serviceName;
    private long totalWishlistCount;
}


