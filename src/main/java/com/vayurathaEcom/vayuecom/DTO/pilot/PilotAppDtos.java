package com.vayurathaEcom.vayuecom.DTO.pilot;

import com.vayurathaEcom.vayuecom.enums.pilots.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class PilotAppDtos {
    private PilotAppDtos() {}
    public record SendOtpRequest(String mobile, PilotOtpPurpose purpose, String fullName, String city) {}

    public record VerifyOtpRequest(String mobile, PilotOtpPurpose purpose, String otp) {}

    /** restored: signing in cancelled a waiting account deletion. */
    public record AuthResponse(String accessToken, PilotMe pilot, boolean restored) {}

    public record EmailRequest(String email) {}

    public record SpecialitiesRequest(List<Long> serviceIds) {}

    public record ProfileUpdateRequest(String fullName, String city, String area, String address,
                                       Integer experienceYears, String licenseNumber, String droneModel,
                                       String bio, Integer serviceRadiusKm) {}

    public record LocationRequest(Double lat, Double lng, String area, Boolean online) {}

    public record ServiceOption(Long id, String serviceId, String serviceName, String description,
                                String serviceImage, String category) {}

    public record SpecialityItem(Long id, String serviceName, String serviceImage) {}

    public record DocumentItem(PilotDocumentType type, boolean uploaded, String fileName,
                               String contentType, LocalDateTime uploadedAt, String viewUrl) {}

    public record TrainingSessionItem(Long id, String title, String description, LocalDateTime startsAt,
                                      String venue, BigDecimal fee, Integer seatsLeft) {}

    public record TrainingSummary(PilotTrainingStatus status, TrainingSessionItem session,
                                  BigDecimal amountPaid, LocalDateTime paidAt,
                                  LocalDateTime completedAt, Integer assessmentScore) {}

    public record TrainingOverview(TrainingSummary current, List<TrainingSessionItem> availableSessions) {}

    public record BookTrainingRequest(Long sessionId) {}

    public record PaymentLinkResponse(String paymentUrl, PilotTrainingStatus status) {}

    public record PilotMe(
            Long id, String fullName, String mobile, String email, Boolean emailVerified,
            String city, String area, String address, String profileImage,
            Integer experienceYears, String licenseNumber, String droneModel, String bio,
            Integer serviceRadiusKm, Double lat, Double lng,
            PilotStatus status, String adminNote,
            PilotKycStatus kycStatus, String kycNote,
            Boolean online, Double rating, Integer ratingCount, Integer completedJobs,
            List<SpecialityItem> specialities,
            int documentsUploaded, int documentsRequired,
            TrainingSummary training,
            String nextStep
    ) {}

    public record JobCard(
            Long id, String jobCode, String serviceName, String packageName,
            String bookingDate, String slotTime,
            String areaPreview, Double distanceKm, BigDecimal payout,
            PilotJobStatus jobStatus
    ) {}

    public record JobDetail(
            Long id, String jobCode, String serviceName, String packageName,
            String bookingDate, String slotTime,
            String customerName, String customerPhone, String address, String notes,
            Double siteLat, Double siteLng, Double distanceKm,
            BigDecimal payout, PilotJobStatus jobStatus,
            LocalDateTime assignedAt, LocalDateTime arrivedAt,
            LocalDateTime startedAt, LocalDateTime completedAt,
            List<JobPhoto> photos
    ) {}

    /**
     * status: OK, NO_LOCATION (booked without a map location), TOO_EARLY (more than 10 days away) or UNAVAILABLE.
     * period: NOW, HOUR (the hour of the booking) or DAY (daytime of that date). warnings: RAIN, WIND, STORM.
     */
    public record JobWeather(
            String status, String period, String condition, Integer temperatureC,
            Integer rainPercent, Integer windKmh, Integer gustKmh, List<String> warnings
    ) {
        public static JobWeather none(String status) {
            return new JobWeather(status, null, null, null, null, null, null, List.of());
        }
    }

    /** One pilot staff can give a booking to. notes: things to check first. blocked: why it is not possible. */
    public record PilotChoice(
            Long id, String name, String mobile, String city, Boolean online, Double rating, Integer completedJobs,
            Double distanceKm, List<String> notes, String blocked, boolean current
    ) {}

    public record AssignPilotRequest(Long pilotId) {}

    public record JobPhoto(Long id, com.vayurathaEcom.vayuecom.enums.pilots.JobPhotoStage stage, String url, LocalDateTime takenAt) {}

    /** reason: needed when the pilot is far from the site or the location is unknown */
    public record ArrivedRequest(Double lat, Double lng, String reason) {}

    public record StartJobRequest(String otp, List<String> checklist) {}

    public record Availability(
            @com.fasterxml.jackson.annotation.JsonFormat(pattern = "HH:mm") java.time.LocalTime workFrom,
            @com.fasterxml.jackson.annotation.JsonFormat(pattern = "HH:mm") java.time.LocalTime workTo,
            List<java.time.LocalDate> daysOff
    ) {}

    public record CancelJobRequest(String reason, String comment) {}

    public record JobLocationRequest(Double lat, Double lng) {}

    public record PushTokenRequest(String token) {}

    public record BookingTracking(
            Long bookingId, String bookingCode, String serviceName,
            PilotJobStatus jobStatus,
            String pilotName, String pilotPhone, String pilotPhoto, Double pilotRating,
            Double pilotLat, Double pilotLng, LocalDateTime pilotLocationUpdatedAt,
            Double siteLat, Double siteLng,
            Double distanceKm, Integer etaMinutes,
            String startOtp,
            LocalDateTime assignedAt, LocalDateTime arrivedAt,
            LocalDateTime startedAt, LocalDateTime completedAt,
            Integer pilotExperienceYears, LocalDateTime pilotMemberSince, Integer pilotCompletedJobs,
            String droneModel, String droneUin, Boolean droneUinVerified
    ) {}

    public record Dashboard(
            String pilotName, Boolean online, PilotStatus status,
            int todayJobs, BigDecimal todayEarnings,
            JobCard nextJob, List<JobCard> availableJobs
    ) {}

    public record Earnings(BigDecimal today, BigDecimal thisWeek, BigDecimal thisMonth, BigDecimal total,
                           int completedJobs, List<JobCard> recent, BonusView bonus) {}

    /** This week's progress and the bonuses earned lately. */
    public record BonusView(int weekJobs, java.time.LocalDate weekEnds, List<BonusTarget> targets, List<BonusItem> earned) {}

    public record BonusTarget(int jobs, BigDecimal amount, boolean earned) {}

    public record BonusItem(java.time.LocalDate weekStart, int jobs, BigDecimal amount, LocalDateTime earnedAt) {}

    public record BonusRule(Long id, Integer jobs, BigDecimal amount) {}

    /** completedAt: when the pilot tapped Complete, if the phone had no internet then */
    public record CompleteJobRequest(java.time.Instant completedAt) {}

    public record AppErrorRequest(String message, String stack, String screen, String appVersion, String device, Boolean fatal) {}

    public record AppErrorGroup(Long id, String message, String stack, String screen, boolean fatal, int count,
                                List<String> pilots, List<String> appVersions, List<String> devices, LocalDateTime lastAt) {}

    public record KycReviewRequest(PilotKycStatus status, String note) {}

    public record TrainingResultRequest(PilotTrainingStatus result, Integer score) {}

    public record TrainingSessionRequest(String title, String description, LocalDateTime startsAt,
                                         String venue, BigDecimal fee, Integer capacity, Boolean active) {}

    public record ReviewForm(
            Long bookingId, String bookingCode, String serviceName,
            String otherPartyName, String otherPartyPhoto,
            boolean canReview, ReviewView myReview,
            List<String> positiveTags, List<String> improveTags
    ) {}

    public record ReviewView(Integer rating, List<String> tags, String comment, LocalDateTime createdAt) {}

    public record ReviewRequest(Integer rating, List<String> tags, String comment) {}

    public record DroneInfo(String droneModel, String droneUin, DroneUinStatus uinStatus, String uinNote,
                            LocalDateTime submittedAt, LocalDateTime verifiedAt) {}

    public record DroneUpdateRequest(String droneModel, String droneUin) {}

    public record UinReviewRequest(DroneUinStatus status, String note) {}

    // ---------------- Admin: pilot overview ----------------

    public record AdminJobItem(
            Long id, String bookingCode, String serviceName, String packageName,
            String bookingDate, String slotTime, String customerName, String address,
            PilotJobStatus jobStatus, BigDecimal payout,
            LocalDateTime assignedAt, LocalDateTime startedAt, LocalDateTime completedAt
    ) {}

    public record AdminReviewItem(
            Long bookingId, String bookingCode, String serviceName, String personName,
            Integer rating, List<String> tags, String comment, LocalDateTime createdAt
    ) {}

    /** id is null when the pilot deleted the account. */
    public record JobWorkPilot(
            Long id, String name, String mobile, String photo, String city, Integer experienceYears,
            Double rating, Integer ratingCount, Integer completedJobs,
            String droneModel, String droneUin, boolean droneUinVerified
    ) {}

    public record JobWork(
            PilotJobStatus jobStatus, JobWorkPilot pilot,
            LocalDateTime assignedAt, LocalDateTime arrivedAt, Integer arrivalDistanceM, String arrivalNote,
            LocalDateTime checklistAt, LocalDateTime startedAt, LocalDateTime completedAt,
            List<JobPhoto> photos
    ) {}

    /** A job this pilot accepted and then gave back. */
    public record AdminCancelItem(
            Long id, String bookingCode, String serviceName, String bookingDate, String slotTime,
            String reason, LocalDateTime cancelledAt
    ) {}

    public record PilotOverview(
            DroneInfo drone,
            AdminJobItem currentJob,
            List<AdminJobItem> upcomingJobs,
            List<AdminJobItem> recentCompleted,
            long completedJobs, long cancelledJobs, long totalAssigned,
            BigDecimal totalEarnings,
            Double rating, Integer ratingCount,
            List<AdminReviewItem> reviewsReceived,
            List<AdminReviewItem> reviewsGiven,
            List<AdminCancelItem> pilotCancelled
    ) {}
}