package com.vayurathaEcom.vayuecom.mapper;

import com.vayurathaEcom.vayuecom.DTO.response.EnrollmentResponse;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;

public class EnrollmentMapper {
    private EnrollmentMapper(){}

    public static EnrollmentResponse toResponse(RpcEnroll entity) {
        return EnrollmentResponse.builder()
                .id(entity.getId())
                .enrollmentId(entity.getEnrollmentId())
                .username(entity.getUsername())
                .email(entity.getEmail())
                .mobile(entity.getMobile())
                .age(entity.getAge())
                .gender(entity.getGender())
                .address(entity.getAddress())
                .city(entity.getCity())
                .state(entity.getState())
                .postalCode(entity.getPostalCode())
                .country(entity.getCountry())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }


}
