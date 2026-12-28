package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.BookingTracking;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.JobPhoto;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.security.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.vayurathaEcom.vayuecom.enums.pilots.DroneUinStatus;

import java.util.List;


@Service
@RequiredArgsConstructor
public class BookingTrackingService {
    private static final double AVG_SPEED_KMH = 25.0;
    private static final double ROAD_FACTOR = 1.3;

    private final PilotJobRepository jobRepository;
    private final PilotRepository pilotRepository;
    private final PilotAppService pilotAppService;
    private final PilotJobPhotoService photoService;
    private final JwtUtils jwtUtils;

    @Transactional(readOnly = true)
    public BookingTracking track(HttpServletRequest request, Long bookingId) {
        ServiceEnrollment e = ownBooking(request, bookingId);

        Pilot pilot = e.getAssignedPilotId() == null ? null : pilotRepository.findById(e.getAssignedPilotId()).orElse(null);
        PilotJobStatus st = e.getPilotJobStatus();
        boolean onTheWay = st == PilotJobStatus.ASSIGNED;

        Double distanceKm = null;
        Integer eta = null;
        if (e.getPilotLat() != null && e.getSiteLat() != null) {
            double d = PilotService.distanceKm(e.getPilotLat(), e.getPilotLng(), e.getSiteLat(), e.getSiteLng());
            distanceKm = Math.round(d * ROAD_FACTOR * 10) / 10.0;
            if (onTheWay) eta = (int) Math.max(1, Math.round(distanceKm / AVG_SPEED_KMH * 60));
        }

        boolean showOtp = st == null || st == PilotJobStatus.ASSIGNED || st == PilotJobStatus.ARRIVED;

        return new BookingTracking(
                e.getId(), e.getServiceEnrollmentId(), e.getServiceName(), st,
                e.getAssignedPilotName(), e.getAssignedPilotPhone(),
                pilot == null ? null : pilotAppService.photoUrl(pilot.getProfileImage()),
                pilot == null ? null : pilot.getRating(),
                st == PilotJobStatus.COMPLETED ? null : e.getPilotLat(),
                st == PilotJobStatus.COMPLETED ? null : e.getPilotLng(),
                e.getPilotLocationUpdatedAt(),
                e.getSiteLat(), e.getSiteLng(),
                distanceKm, eta,
                showOtp ? e.getStartJobOtp() : null,
                e.getPilotAssignedAt(), e.getPilotArrivedAt(), e.getJobStartedAt(), e.getJobCompletedAt(),
                pilot == null ? null : pilot.getExperienceYears(),
                pilot == null ? null : pilot.getCreatedAt(),
                pilot == null ? null : pilot.getCompletedJobs(),
                pilot == null ? null : pilot.getDroneModel(),
                pilot == null ? null : pilot.getDroneUin(),
                pilot != null && pilot.getDroneUinStatus() == DroneUinStatus.VERIFIED);
    }

    /** The pilot's before and after photos. Only when the work is done: until then the pilot can still change them. */
    @Transactional(readOnly = true)
    public List<JobPhoto> photos(HttpServletRequest request, Long bookingId) {
        ServiceEnrollment e = ownBooking(request, bookingId);
        return e.getPilotJobStatus() == PilotJobStatus.COMPLETED ? photoService.list(e.getAssignedPilotId(), e.getId()) : List.of();
    }

    private ServiceEnrollment ownBooking(HttpServletRequest request, Long bookingId) {
        String email = customerEmail(request);
        return jobRepository.findById(bookingId)
                .filter(x -> x.getEmail() != null && x.getEmail().equalsIgnoreCase(email))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
    }

    public String customerEmail(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please login");
        String token = header.substring(7).trim();
        if (!jwtUtils.isTokenValid(token) || !"MOBILE_USER".equals(jwtUtils.extractUserType(token))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please login");
        }
        String email = jwtUtils.extractEmail(token);
        if (email == null || email.isBlank()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please login");
        return email.trim();
    }
}
