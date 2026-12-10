package com.vayurathaEcom.vayuecom.DTO.repair;

import com.vayurathaEcom.vayuecom.enums.repair.RepairStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class RepairDtos {

    public record CreateRepairRequest(
            @NotBlank(message = "Drone model is required")
            @Size(max = 100)
            String droneModel,

            @NotBlank(message = "Problem type is required")
            @Size(max = 100)
            String problemType,

            @Size(max = 500, message = "Description must be 500 characters or fewer")
            String description,

            @NotBlank(message = "Service method is required")
            @Size(max = 50)
            String serviceMethod
    ) {
    }

    public record UpdateRepairStatusRequest(
            RepairStatus status,
            BigDecimal estimatedCost,
            @Size(max = 500)
            String adminRemarks,
            Long assignedToUserId
    ) {
    }

    public record RepairAssigneeOption(
            Long id,
            String name,
            String email
    ) {
    }

    public record RepairRequestResponse(
            Long id,
            Long userId,
            String customerName,
            String customerEmail,
            String customerMobile,
            String droneModel,
            String problemType,
            String description,
            String serviceMethod,
            RepairStatus status,
            BigDecimal estimatedCost,
            String adminRemarks,
            Long assignedToUserId,
            String assignedToName,
            String assignedToEmail,
            LocalDateTime assignedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }
}