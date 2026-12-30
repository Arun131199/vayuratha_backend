package com.vayurathaEcom.vayuecom.DTO.pilot;

import com.vayurathaEcom.vayuecom.enums.pilots.PilotKycStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotTrainingStatus;

import java.time.LocalDateTime;
import java.util.List;

public final class PilotDtos {
    private PilotDtos() {}

    public record PilotStatusRequest(PilotStatus status, String note) {}

    public record PilotSpecialitiesRequest(List<Long> serviceIds) {}

    public record SpecialityDto(Long id, String serviceId, String serviceName, String serviceImage) {}

    public record PilotProfileDto(
            Long id,
            Long userId,
            String fullName,
            String mobile,
            String email,
            String profileImage,
            String city,
            String area,
            String address,
            Double lat,
            Double lng,
            Integer serviceRadiusKm,
            Integer experienceYears,
            String licenseNumber,
            String droneModel,
            String bio,
            PilotStatus status,
            String adminNote,
            Boolean online,
            Double rating,
            Integer ratingCount,
            Integer completedJobs,
            List<SpecialityDto> specialities,
            LocalDateTime locationUpdatedAt,
            LocalDateTime createdAt,
            Boolean emailVerified,
            PilotKycStatus kycStatus,
            String kycNote,
            PilotTrainingStatus trainingStatus,
            String trainingSessionTitle,
            LocalDateTime trainingStartsAt,
            java.math.BigDecimal trainingAmountPaid,
            Integer assessmentScore,
            int documentsUploaded,
            /* when the account will be deleted, null when the pilot did not ask for it */
            LocalDateTime deletesAt
    ) {}

    public record PilotCardDto(
            Long id,
            String fullName,
            String profileImage,
            String city,
            String area,
            Integer experienceYears,
            String droneModel,
            String bio,
            Boolean online,
            Double rating,
            Integer ratingCount,
            Integer completedJobs,
            Double distanceKm,
            List<SpecialityDto> specialities,
            Double approxLat,
            Double approxLng
    ) {}

    public record DiscoverServiceSection(
            Long serviceId,
            String serviceCode,
            String serviceName,
            String serviceImage,
            String category,
            int totalPilots,
            List<PilotCardDto> pilots
    ) {}

    public record ServicePilotCountDto(Long serviceId, String serviceName, long approved, long pending, long online) {}
}