package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.DroneInfo;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.DroneUpdateRequest;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.UinReviewRequest;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enums.pilots.DroneUinStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class PilotDroneService {

    private static final String UIN_REGEX = "^[A-Z0-9]{6,20}$";
    private final PilotRepository pilotRepository;
    private final PilotNotificationService notificationService;

    @Transactional(readOnly = true)
    public DroneInfo get(Long pilotId) {
        return toInfo(load(pilotId));
    }

    @Transactional
    public DroneInfo update(Long pilotId, DroneUpdateRequest req) {
        if (req == null) throw new IllegalArgumentException("Enter your drone details");
        Pilot p = load(pilotId);

        if (req.droneModel() != null) {
            String model = req.droneModel().trim();
            if (model.isEmpty()) throw new IllegalArgumentException("Drone model is required");
            if (model.length() > 120) throw new IllegalArgumentException("Drone model is too long");
            p.setDroneModel(model);
        }

        if (req.droneUin() != null) {
            String uin = normalise(req.droneUin());
            if (!uin.matches(UIN_REGEX)) {
                throw new IllegalArgumentException("Enter a valid UIN (6-20 letters and numbers, as shown on your Digital Sky certificate)");
            }
            if (!Objects.equals(uin, p.getDroneUin())) {
                if (pilotRepository.existsByDroneUinIgnoreCaseAndDroneUinStatusAndIdNot(uin, DroneUinStatus.VERIFIED, pilotId)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "This UIN is already registered with another partner");
                }
                p.setDroneUin(uin);
                p.setDroneUinStatus(DroneUinStatus.SUBMITTED);
                p.setDroneUinNote(null);
                p.setDroneUinSubmittedAt(LocalDateTime.now());
                p.setDroneUinVerifiedAt(null);
            }
        }
        return toInfo(pilotRepository.save(p));
    }

    @Transactional
    public DroneInfo review(Long pilotId, UinReviewRequest req) {
        if (req == null || (req.status() != DroneUinStatus.VERIFIED && req.status() != DroneUinStatus.REJECTED)) {
            throw new IllegalArgumentException("status must be VERIFIED or REJECTED");
        }
        Pilot p = pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pilot not found"));
        if (p.getDroneUin() == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "Pilot has not submitted a UIN yet");

        if (req.status() == DroneUinStatus.REJECTED) {
            String note = req.note() == null ? "" : req.note().trim();
            if (note.isEmpty()) throw new IllegalArgumentException("Tell the pilot why the UIN was rejected");
            p.setDroneUinNote(note.length() > 500 ? note.substring(0, 500) : note);
            p.setDroneUinVerifiedAt(null);
        } else {
            if (pilotRepository.existsByDroneUinIgnoreCaseAndDroneUinStatusAndIdNot(p.getDroneUin(), DroneUinStatus.VERIFIED, pilotId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This UIN is already verified for another partner");
            }
            p.setDroneUinNote(null);
            p.setDroneUinVerifiedAt(LocalDateTime.now());
        }
        p.setDroneUinStatus(req.status());
        log.info("Admin set UIN {} for pilot {} to {}", p.getDroneUin(), pilotId, req.status());
        Pilot saved = pilotRepository.save(p);
        notificationService.pilotUin(saved, req.status(), req.note());
        return toInfo(saved);
    }

    public static DroneInfo toInfo(Pilot p) {
        return new DroneInfo(p.getDroneModel(), p.getDroneUin(), status(p), p.getDroneUinNote(),
                p.getDroneUinSubmittedAt(), p.getDroneUinVerifiedAt());
    }

    private static DroneUinStatus status(Pilot p) {
        if (p.getDroneUinStatus() != null) return p.getDroneUinStatus();
        return p.getDroneUin() == null ? DroneUinStatus.NOT_SUBMITTED : DroneUinStatus.SUBMITTED;
    }

    private static String normalise(String raw) {
        return raw.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
    }

    private Pilot load(Long pilotId) {
        return pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Partner account not found"));
    }
}
