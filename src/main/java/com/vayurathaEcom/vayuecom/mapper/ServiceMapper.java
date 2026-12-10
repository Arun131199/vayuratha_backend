package com.vayurathaEcom.vayuecom.mapper;

import com.vayurathaEcom.vayuecom.DTO.response.ServiceResponseDTO;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;

public class ServiceMapper {
    private ServiceMapper() {}

    public static ServiceResponseDTO toResponse(ServiceEntity entity) {
        if (entity == null) return null;
        return ServiceResponseDTO.builder()
                .id(entity.getId())
                .serviceId(entity.getServiceId())
                .serviceName(entity.getServiceName())
                .aboutService(entity.getAboutService())
                .useCases(entity.getUseCases())
                .traditionalSpecific(entity.getTraditionalSpecific())
                .droneSpecific(entity.getDroneSpecific())
                .serviceImage(entity.getServiceImage())
                .photos(entity.getPhotos())
                .category(entity.getCategory())
                .active(entity.getActive())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}