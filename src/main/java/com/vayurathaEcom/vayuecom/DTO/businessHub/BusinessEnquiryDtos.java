package com.vayurathaEcom.vayuecom.DTO.businessHub;

import com.vayurathaEcom.vayuecom.enums.businessHub.BusinessEnquiryStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class BusinessEnquiryDtos {
    public record CreateBusinessEnquiryRequest(
            @NotBlank(message = "Service type is required")
            @Size(max = 150)
            String serviceType,

            @NotBlank(message = "Organisation is required")
            @Size(max = 200)
            String organisation,

            @NotBlank(message = "Requirement is required")
            String requirement
    ) {
    }

    public record UpdateBusinessEnquiryRequest(
            BusinessEnquiryStatus status,
            String adminNotes,
            Long assignedToUserId
    ) {
    }

    public record BusinessEnquiryResponse(
            Long id,
            Long userId,
            String contactName,
            String contactEmail,
            String contactMobile,
            String serviceType,
            String organisation,
            String requirement,
            BusinessEnquiryStatus status,
            String adminNotes,
            Long assignedToUserId,
            String assignedToName,
            String assignedToEmail,
            LocalDateTime assignedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record AssigneeOption(
            Long id,
            String name,
            String email
    ) {
    }


}
