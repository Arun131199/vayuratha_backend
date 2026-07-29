package com.vayurathaEcom.vayuecom.mapper;

import com.vayurathaEcom.vayuecom.DTO.response.ServiceEnrollmentResponse;
import com.vayurathaEcom.vayuecom.enitity.ServiceEnrollment;

public class ServiceEnrollmentMapper {
    private ServiceEnrollmentMapper() {}

    public static ServiceEnrollmentResponse
    toResponse(ServiceEnrollment entity) {
        if (entity == null) return null;

        return ServiceEnrollmentResponse.builder()
                .id(entity.getId())
                .serviceEnrollmentId(
                        entity.getServiceEnrollmentId())
                .fullName(entity.getFullName())
                .serviceName(entity.getServiceName())
                .email(entity.getEmail())
                .mobileNumber(entity.getMobileNumber())
                .bookingDate(entity.getBookingDate())
                .slotTime(entity.getSlotTime())
                .address(entity.getAddress())
                .additionalNotes(
                        entity.getAdditionalNotes())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
