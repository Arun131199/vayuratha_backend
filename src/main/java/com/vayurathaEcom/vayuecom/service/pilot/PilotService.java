package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.DocumentItem;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.KycReviewRequest;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.TrainingResultRequest;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.TrainingSessionItem;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.TrainingSessionRequest;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotDtos.*;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotTrainingSession;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotKycStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotTrainingStatus;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotDocumentRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotTrainingSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PilotService {

    private static final int DEFAULT_RADIUS_KM = 30;
    private static final int MAX_RADIUS_KM = 200;
    private static final int PILOTS_PER_SECTION = 10;

    private final PilotRepository pilotRepository;
    private final ServiceRepository serviceRepository;
    private final PilotDocumentRepository documentRepository;
    private final PilotTrainingSessionRepository sessionRepository;
    private final PilotAppService pilotAppService;
    private final PilotAccountService accountService;
    private final PilotNotificationService notificationService;


    @Transactional(readOnly = true)
    public List<DiscoverServiceSection> discover(Double lat, Double lng, Integer radiusKm, boolean onlineOnly) {
        validateLatLng(lat, lng);
        int radius = normaliseRadius(radiusKm);
        List<Pilot> nearby = nearbyApprovedPilots(lat, lng, radius, onlineOnly, true);

        List<DiscoverServiceSection> sections = new ArrayList<>();
        for (ServiceEntity service : serviceRepository.findByActiveTrue()) {
            List<PilotCardDto> pilots = nearby.stream()
                    .filter(p -> offersService(p, service.getId()))
                    .map(p -> toCard(p, lat, lng))
                    .sorted(cardOrder())
                    .toList();
            if (pilots.isEmpty()) continue;
            sections.add(new DiscoverServiceSection(service.getId(), service.getServiceId(), service.getServiceName(),
                    service.getServiceImage(), service.getCategory(), pilots.size(),
                    pilots.stream().limit(PILOTS_PER_SECTION).toList()));
        }
        sections.sort(Comparator.comparingInt(DiscoverServiceSection::totalPilots).reversed());
        return sections;
    }

    @Transactional(readOnly = true)
    public List<PilotCardDto> pilotsForService(Long serviceId, Double lat, Double lng, Integer radiusKm, boolean onlineOnly) {
        validateLatLng(lat, lng);
        serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found"));
        int radius = normaliseRadius(radiusKm);
        boolean respectReach = radius <= DEFAULT_RADIUS_KM;
        return nearbyApprovedPilots(lat, lng, radius, onlineOnly, respectReach).stream()
                .filter(p -> offersService(p, serviceId))
                .map(p -> toCard(p, lat, lng))
                .sorted(cardOrder())
                .toList();
    }

    @Transactional(readOnly = true)
    public PilotCardDto publicProfile(Long pilotId, Double lat, Double lng) {
        Pilot p = pilotRepository.findWithSpecialitiesById(pilotId)
                .filter(x -> x.getStatus() == PilotStatus.APPROVED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pilot not found"));
        return toCard(p, lat, lng);
    }

    @Transactional(readOnly = true)
    public List<PilotProfileDto> adminList(PilotStatus status, Long serviceId) {
        return pilotRepository.findAllWithSpecialities().stream()
                .filter(p -> status == null || p.getStatus() == status)
                .filter(p -> serviceId == null || offersService(p, serviceId))
                .map(this::toProfile)
                .toList();
    }

    @Transactional(readOnly = true)
    public PilotProfileDto adminGet(Long id) {
        return toProfile(loadForAdmin(id));
    }

    @Transactional(readOnly = true)
    public List<DocumentItem> adminDocuments(Long id) {
        loadForAdmin(id);
        return pilotAppService.documents(id);
    }

    @Transactional
    public PilotProfileDto adminUpdateStatus(Long id, PilotStatusRequest req) {
        if (req == null || req.status() == null) throw new IllegalArgumentException("status is required");
        Pilot p = loadForAdmin(id);
        if (p.getDeletionRequestedAt() != null) throw new ResponseStatusException(HttpStatus.CONFLICT, "This pilot asked to delete the account. It comes back only when the pilot signs in again");
        if (req.status() == PilotStatus.APPROVED) {
            if (p.getKycStatus() != PilotKycStatus.VERIFIED) throw new IllegalArgumentException("Verify the pilot's KYC documents first");
            if (p.getTrainingStatus() != PilotTrainingStatus.COMPLETED) throw new IllegalArgumentException("Pilot must complete training first");
            p.setApprovedAt(LocalDateTime.now());
        }
        p.setStatus(req.status());
        p.setAdminNote(trimOrNull(req.note()));
        if (req.status() != PilotStatus.APPROVED) p.setOnline(false);
        Pilot savedStatus = pilotRepository.save(p);
        notificationService.pilotStatus(savedStatus, req.status(), req.note());
        return toProfile(savedStatus);
    }

    @Transactional
    public PilotProfileDto adminReviewKyc(Long id, KycReviewRequest req) {
        if (req == null || (req.status() != PilotKycStatus.VERIFIED && req.status() != PilotKycStatus.REJECTED)) {
            throw new IllegalArgumentException("status must be VERIFIED or REJECTED");
        }
        Pilot p = loadForAdmin(id);
        if (p.getDeletionRequestedAt() != null) throw new ResponseStatusException(HttpStatus.CONFLICT, "This pilot asked to delete the account. It comes back only when the pilot signs in again");
        if (p.getKycStatus() == PilotKycStatus.NOT_SUBMITTED) throw new IllegalArgumentException("Pilot has not uploaded all documents yet");
        if (req.status() == PilotKycStatus.REJECTED && (req.note() == null || req.note().isBlank())) {
            throw new IllegalArgumentException("Tell the pilot what to fix");
        }
        p.setKycStatus(req.status());
        p.setKycNote(trimOrNull(req.note()));
        p.setKycVerifiedAt(req.status() == PilotKycStatus.VERIFIED ? LocalDateTime.now() : null);
        Pilot savedKyc = pilotRepository.save(p);
        notificationService.pilotKyc(savedKyc, req.status(), req.note());
        return toProfile(savedKyc);
    }

    @Transactional
    public PilotProfileDto adminTrainingResult(Long id, TrainingResultRequest req) {
        if (req == null || (req.result() != PilotTrainingStatus.COMPLETED && req.result() != PilotTrainingStatus.FAILED)) {
            throw new IllegalArgumentException("result must be COMPLETED or FAILED");
        }
        if (req.score() != null && (req.score() < 0 || req.score() > 100)) throw new IllegalArgumentException("score must be 0-100");
        Pilot p = loadForAdmin(id);
        if (p.getTrainingStatus() != PilotTrainingStatus.BOOKED && p.getTrainingStatus() != PilotTrainingStatus.COMPLETED) {
            throw new IllegalArgumentException("Pilot has not paid for training");
        }
        p.setTrainingStatus(req.result());
        p.setAssessmentScore(req.score());
        p.setTrainingCompletedAt(req.result() == PilotTrainingStatus.COMPLETED ? LocalDateTime.now() : null);
        if (req.result() == PilotTrainingStatus.FAILED) {
            p.setTrainingPaymentLinkId(null);
            p.setTrainingPaymentLinkUrl(null);
        }
        Pilot savedTraining = pilotRepository.save(p);
        notificationService.pilotTraining(savedTraining, req.result());
        return toProfile(savedTraining);
    }

    @Transactional
    public PilotProfileDto adminUpdateSpecialities(Long id, PilotSpecialitiesRequest req) {
        if (req == null || req.serviceIds() == null || req.serviceIds().isEmpty()) {
            throw new IllegalArgumentException("Select at least one service");
        }
        pilotAppService.updateSpecialities(id, req.serviceIds());
        return adminGet(id);
    }

    @Transactional(readOnly = true)
    public List<ServicePilotCountDto> adminCountsByService() {
        List<Pilot> all = pilotRepository.findAllWithSpecialities();
        List<ServicePilotCountDto> out = new ArrayList<>();
        for (ServiceEntity s : serviceRepository.findByActiveTrue()) {
            long approved = 0, pending = 0, online = 0;
            for (Pilot p : all) {
                if (!offersService(p, s.getId())) continue;
                if (p.getStatus() == PilotStatus.APPROVED) approved++;
                if (p.getStatus() == PilotStatus.PENDING) pending++;
                if (p.getStatus() == PilotStatus.APPROVED && Boolean.TRUE.equals(p.getOnline())) online++;
            }
            out.add(new ServicePilotCountDto(s.getId(), s.getServiceName(), approved, pending, online));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<TrainingSessionItem> adminSessions() {
        return sessionRepository.findAllByOrderByStartsAtDesc().stream().map(pilotAppService::toSessionItem).toList();
    }

    @Transactional
    public TrainingSessionItem adminSaveSession(Long id, TrainingSessionRequest req) {
        if (req == null) throw new IllegalArgumentException("Request body is required");
        PilotTrainingSession s = id == null ? new PilotTrainingSession()
                : sessionRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));
        if (id == null || req.title() != null) {
            if (req.title() == null || req.title().isBlank()) throw new IllegalArgumentException("Title is required");
            s.setTitle(req.title().trim());
        }
        if (id == null || req.startsAt() != null) {
            if (req.startsAt() == null) throw new IllegalArgumentException("Start date & time is required");
            s.setStartsAt(req.startsAt());
        }
        if (id == null || req.fee() != null) {
            if (req.fee() == null || req.fee().compareTo(BigDecimal.ONE) < 0) throw new IllegalArgumentException("Fee must be at least ₹1");
            s.setFee(req.fee());
        }
        if (req.description() != null) s.setDescription(trimOrNull(req.description()));
        if (req.venue() != null) s.setVenue(trimOrNull(req.venue()));
        if (req.capacity() != null) s.setCapacity(Math.max(1, req.capacity()));
        else if (s.getCapacity() == null) s.setCapacity(30);
        if (req.active() != null) s.setActive(req.active());
        else if (s.getActive() == null) s.setActive(true);
        return pilotAppService.toSessionItem(sessionRepository.save(s));
    }

    private Pilot loadForAdmin(Long id) {
        return pilotRepository.findWithSpecialitiesById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pilot not found"));
    }

    private List<Pilot> nearbyApprovedPilots(Double lat, Double lng, int radiusKm, boolean onlineOnly, boolean respectReach) {
        return pilotRepository.findAllWithSpecialitiesByStatus(PilotStatus.APPROVED).stream()
                .filter(p -> !onlineOnly || Boolean.TRUE.equals(p.getOnline()))
                .filter(p -> {
                    if (lat == null || lng == null) return true;
                    if (p.getLat() == null || p.getLng() == null) return false;
                    double d = distanceKm(lat, lng, p.getLat(), p.getLng());
                    int pilotReach = p.getServiceRadiusKm() != null ? p.getServiceRadiusKm() : DEFAULT_RADIUS_KM;
                    return d <= radiusKm && (!respectReach || d <= pilotReach);
                })
                .toList();
    }

    private static Comparator<PilotCardDto> cardOrder() {
        return Comparator
                .comparing((PilotCardDto c) -> !Boolean.TRUE.equals(c.online()))
                .thenComparing(c -> c.distanceKm() == null ? Double.MAX_VALUE : c.distanceKm())
                .thenComparing(c -> -(c.rating() == null ? 0 : c.rating()));
    }

    private static boolean offersService(Pilot p, Long serviceId) {
        return p.getSpecialities().stream().anyMatch(s -> Objects.equals(s.getId(), serviceId));
    }

    static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static int normaliseRadius(Integer radiusKm) {
        if (radiusKm == null || radiusKm <= 0) return DEFAULT_RADIUS_KM;
        return Math.min(radiusKm, MAX_RADIUS_KM);
    }

    private static void validateLatLng(Double lat, Double lng) {
        if ((lat == null) != (lng == null)) throw new IllegalArgumentException("Send both lat and lng");
        if (lat != null && (lat < -90 || lat > 90 || lng < -180 || lng > 180)) {
            throw new IllegalArgumentException("Invalid location");
        }
    }

    private static SpecialityDto toSpeciality(ServiceEntity s) {
        return new SpecialityDto(s.getId(), s.getServiceId(), s.getServiceName(), s.getServiceImage());
    }

    private PilotCardDto toCard(Pilot p, Double lat, Double lng) {
        Double distance = null;
        if (lat != null && lng != null && p.getLat() != null && p.getLng() != null) {
            distance = Math.round(distanceKm(lat, lng, p.getLat(), p.getLng()) * 10) / 10.0;
        }
        return new PilotCardDto(
                p.getId(), p.getFullName(), pilotAppService.photoUrl(p.getProfileImage()), p.getCity(), p.getArea(),
                p.getExperienceYears(), p.getDroneModel(), p.getBio(), p.getOnline(),
                p.getRating(), p.getRatingCount(), p.getCompletedJobs(), distance,
                p.getSpecialities().stream().map(PilotService::toSpeciality).toList(),
                roundForMap(p.getLat()),
                roundForMap(p.getLng())
        );
    }

    private static Double roundForMap(Double v) {
        return v == null ? null : Math.round(v * 100) / 100.0;
    }

    private PilotProfileDto toProfile(Pilot p) {
        PilotTrainingSession session = p.getTrainingSessionId() == null ? null
                : sessionRepository.findById(p.getTrainingSessionId()).orElse(null);
        return new PilotProfileDto(
                p.getId(), p.getUserId(), p.getFullName(), p.getMobile(), p.getEmail(), pilotAppService.photoUrl(p.getProfileImage()),
                p.getCity(), p.getArea(), p.getAddress(), p.getLat(), p.getLng(), p.getServiceRadiusKm(),
                p.getExperienceYears(), p.getLicenseNumber(), p.getDroneModel(), p.getBio(),
                p.getStatus(), p.getAdminNote(), p.getOnline(), p.getRating(), p.getRatingCount(),
                p.getCompletedJobs(),
                p.getSpecialities().stream().map(PilotService::toSpeciality).toList(),
                p.getLocationUpdatedAt(), p.getCreatedAt(),
                p.getEmailVerified(), p.getKycStatus(), p.getKycNote(), p.getTrainingStatus(),
                session == null ? null : session.getTitle(),
                session == null ? null : session.getStartsAt(),
                p.getTrainingAmountPaid(), p.getAssessmentScore(),
                documentRepository.findByPilotId(p.getId()).size(),
                accountService.deletesAt(p)
        );
    }

    private static String trimOrNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}