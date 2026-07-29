package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class WishlistResponseDTO {
    private Long id;
    private Long serviceId;
    private String serviceEntityId;
    private String serviceName;
    private String aboutService;
    private String serviceImage;
    private List<String> useCases;
    private LocalDateTime addedAt;
}
