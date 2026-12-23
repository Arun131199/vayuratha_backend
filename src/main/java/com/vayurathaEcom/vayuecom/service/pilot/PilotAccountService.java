package com.vayurathaEcom.vayuecom.service.pilot;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotDocument;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayout;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Deletes a pilot's own account. Personal details, KYC files, bank details and the login go away.
 * Bookings, reviews and payout records stay for accounts, without the pilot's name, phone, location or bank details.
 * What is kept must match the text of the public /delete-account page.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PilotAccountService {

    static final String DELETED_NAME = "Former partner";
    private static final Set<PilotJobStatus> ACTIVE =
            EnumSet.of(PilotJobStatus.ASSIGNED, PilotJobStatus.ARRIVED, PilotJobStatus.IN_PROGRESS);

    private final PilotRepository pilotRepository;
    private final PilotDocumentRepository documentRepository;
    private final PilotOtpRepository otpRepository;
    private final PilotJobDeclineRepository declineRepository;
    private final PilotJobCancellationRepository cancellationRepository;
    private final PilotDayOffRepository dayOffRepository;
    private final PilotAppErrorRepository appErrorRepository;
    private final PilotBonusRepository bonusRepository;
    private final PilotJobRepository jobRepository;
    private final PilotPayoutJobRepository payoutJobRepository;
    private final PilotPayoutRepository payoutRepository;
    private final PilotPayoutAccountRepository payoutAccountRepository;
    private final Storage storage;

    @Value("${gcp.storage.bucket-name}")
    private String bucketName;

    @Transactional
    public void delete(Long pilotId) {
        Pilot pilot = pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Partner account not found. Please sign in again"));

        List<ServiceEnrollment> jobs = jobRepository.findByAssignedPilotIdOrderByCreatedAtDesc(pilotId);
        if (jobs.stream().anyMatch(j -> j.getCancelledAt() == null && ACTIVE.contains(j.getPilotJobStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have a job in progress. Finish it, then delete your account");
        }
        List<PilotPayout> payouts = payoutRepository.findByPilotIdOrderByCreatedAtDesc(pilotId);
        if (!payoutJobRepository.findUnpaid(pilotId, LocalDateTime.now().plusYears(1)).isEmpty()
                || !bonusRepository.findByPilotIdAndPayoutIdIsNullAndEarnedAtBefore(pilotId, LocalDateTime.now().plusYears(1)).isEmpty()
                || payouts.stream().anyMatch(p -> p.getStatus() == PilotPayout.Status.PROCESSING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You still have earnings to be paid. Delete your account after the payout, or contact support");
        }

        List<PilotDocument> documents = documentRepository.findByPilotId(pilotId);
        documents.forEach(d -> deleteFile(pilotId, d.getStorageKey()));
        if (documents.stream().noneMatch(d -> d.getStorageKey().equals(pilot.getProfileImage()))) {
            deleteFile(pilotId, pilot.getProfileImage());
        }

        for (ServiceEnrollment job : jobs) {
            job.setAssignedPilotName(DELETED_NAME);
            job.setAssignedPilotPhone(null);
            job.setPilotLat(null);
            job.setPilotLng(null);
            job.setPilotCurrentArea(null);
            job.setPilotLocationUpdatedAt(null);
        }
        jobRepository.saveAll(jobs);
        payouts.forEach(p -> p.setDestination(null));
        payoutRepository.saveAll(payouts);

        documentRepository.deleteAll(documents);
        payoutAccountRepository.findByPilotId(pilotId).ifPresent(payoutAccountRepository::delete);
        declineRepository.deleteByPilotId(pilotId);
        cancellationRepository.deleteByPilotId(pilotId);
        dayOffRepository.deleteByPilotId(pilotId);
        appErrorRepository.deleteByPilotId(pilotId);
        otpRepository.deleteByMobile(pilot.getMobile());
        pilotRepository.delete(pilot);
        log.info("Pilot {} deleted their account", pilotId);
    }

    /** Files go first: if one cannot be removed, nothing in the database changes and the pilot can try again. */
    private void deleteFile(Long pilotId, String key) {
        if (key == null || key.isBlank()) return;
        if (key.startsWith("http")) {
            log.warn("Pilot {} deleted their account: remove the old photo outside our bucket by hand", pilotId);
            return;
        }
        try {
            storage.delete(BlobId.of(bucketName, key));
        } catch (Exception e) {
            log.error("Could not delete a file of pilot {}: {}", pilotId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not delete your account. Please try again");
        }
    }
}
