package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CartItemResponse {
    private Long cartItemId;
    private Long serviceId;
    private String serviceEntityId;
    private String serviceName;
    private String aboutService;
    private String serviceImage;
    private Integer quantity;
    private LocalDateTime addedAt;
}
