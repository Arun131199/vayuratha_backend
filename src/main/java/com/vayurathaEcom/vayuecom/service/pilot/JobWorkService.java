package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.JobWork;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.JobWorkPilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.DroneUinStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** For staff: who did a booking and the proof of the work. */
@Service
@RequiredArgsConstructor
public class JobWorkService {

    private final PilotJobRepository jobRepository;
    private final PilotRepository pilotRepository;
    private final PilotAppService appService;
    private final PilotJobPhotoService photoService;

    @Transactional(readOnly = true)
    public JobWork work(Long bookingId) {
        ServiceEnrollment e = jobRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        Long pilotId = e.getAssignedPilotId();
        JobWorkPilot pilot = pilotId == null ? null : pilotRepository.findById(pilotId)
                .map(p -> new JobWorkPilot(p.getId(), p.getFullName(), p.getMobile(), appService.photoUrl(p.getProfileImage()),
                        p.getCity(), p.getExperienceYears(), p.getRating(), p.getRatingCount(), p.getCompletedJobs(),
                        p.getDroneModel(), p.getDroneUin(), p.getDroneUinStatus() == DroneUinStatus.VERIFIED))
                .orElseGet(() -> new JobWorkPilot(null, e.getAssignedPilotName(), null, null, null, null, null, null, null, null, null, false));
        return new JobWork(e.getPilotJobStatus(), pilot, e.getPilotAssignedAt(), e.getPilotArrivedAt(),
                e.getPilotArrivalDistanceM(), e.getPilotArrivalNote(), e.getPilotChecklistAt(),
                e.getJobStartedAt(), e.getJobCompletedAt(), photoService.list(pilotId, bookingId));
    }
}
