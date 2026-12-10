package com.vayurathaEcom.vayuecom.mapper;

import com.vayurathaEcom.vayuecom.DTO.response.ServiceEnrollmentResponse;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;

public class ServiceEnrollmentMapper {
    private ServiceEnrollmentMapper() {}

    public static ServiceEnrollmentResponse toResponse(ServiceEnrollment entity) {
        if (entity == null) return null;

        return ServiceEnrollmentResponse.builder()
                .id(entity.getId())
                .serviceEnrollmentId(entity.getServiceEnrollmentId())
                .fullName(entity.getFullName())
                .serviceId(entity.getServiceId())
                .serviceName(entity.getServiceName())
                .packageId(entity.getPackageId())
                .packageName(entity.getPackageName())
                .amount(entity.getAmount())
                .paymentStatus(entity.getPaymentStatus())
                .paymentReference(entity.getPaymentReference())
                .assignedPilotId(entity.getAssignedPilotId())
                .assignedPilotName(entity.getAssignedPilotName())
                .assignedPilotPhone(entity.getAssignedPilotPhone())
                .startJobOtp(entity.getStartJobOtp())
                .jobStartedAt(entity.getJobStartedAt())
                .jobCompletedAt(entity.getJobCompletedAt())
                .email(entity.getEmail())
                .mobileNumber(entity.getMobileNumber())
                .bookingDate(entity.getBookingDate())
                .slotTime(entity.getSlotTime())
                .address(entity.getAddress())
                .additionalNotes(entity.getAdditionalNotes())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())

                .build();
    }
}