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
public class ServiceResponseDTO {private Long id;
    private String serviceId;
    private String serviceName;
    private String aboutService;
    private List<String> useCases;
    private List<String> traditionalSpecific;
    private List<String> droneSpecific;
    private String serviceImage;
    private List<String> photos;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String category;
    private Boolean active;
}
