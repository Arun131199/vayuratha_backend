package com.vayurathaEcom.vayuecom.service.pilot;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotDocument;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayout;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Deletes a pilot's own account. First the account is closed and hidden for some days (pilot.account.delete-after-days);
 * signing in again in that time brings it back. After that personal details, KYC files, bank details and the login go away.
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

    private final TransactionTemplate transactions;

    @Value("${gcp.storage.bucket-name}")
    private String bucketName;

    @Value("${pilot.account.delete-after-days:30}")
    private int deleteAfterDays;

    /** Closes the account now. Returns when it will be deleted. */
    @Transactional
    public LocalDateTime requestDeletion(Long pilotId) {
        pilotRepository.findByIdForUpdate(pilotId); // not while a job is being accepted
        Pilot pilot = load(pilotId);
        checkNothingOpen(pilotId);
        pilot.setDeletionRequestedAt(LocalDateTime.now());
        pilot.setStatusBeforeDeletion(pilot.getStatus());
        pilot.setStatus(PilotStatus.SUSPENDED); // hides the pilot from customers, new jobs and the map
        pilot.setOnline(false);
        pilot.setPushToken(null);
        pilotRepository.save(pilot);
        log.info("Pilot {} asked to delete their account", pilotId);
        return deletesAt(pilot);
    }

    /** The pilot signed in again. Returns true when a waiting deletion was cancelled. */
    @Transactional
    public boolean keepAccount(Pilot pilot) {
        if (pilot.getDeletionRequestedAt() == null) return false;
        pilot.setDeletionRequestedAt(null);
        pilot.setStatus(pilot.getStatusBeforeDeletion() == null ? PilotStatus.PENDING : pilot.getStatusBeforeDeletion());
        pilot.setStatusBeforeDeletion(null);
        pilotRepository.save(pilot);
        log.info("Pilot {} signed in again and keeps their account", pilot.getId());
        return true;
    }

    /** Null when no deletion is waiting. */
    public LocalDateTime deletesAt(Pilot pilot) {
        return pilot.getDeletionRequestedAt() == null ? null : pilot.getDeletionRequestedAt().plusDays(deleteAfterDays);
    }

    @Scheduled(initialDelay = 5 * 60_000, fixedDelay = 6 * 60 * 60_000)
    public void deleteWaitingAccounts() {
        LocalDateTime before = LocalDateTime.now().minusDays(deleteAfterDays);
        for (Long id : pilotRepository.findIdsToDelete(before)) {
            try {
                transactions.executeWithoutResult(tx -> {
                    pilotRepository.findByIdForUpdate(id);
                    // Read again under the lock: the pilot may have signed in a moment ago
                    if (pilotRepository.findIdsToDelete(before).contains(id)) delete(id);
                });
            } catch (Exception e) {
                log.error("Account of pilot {} could not be deleted yet, it will be tried again: {}", id, e.getMessage());
            }
        }
    }

    private Pilot load(Long pilotId) {
        return pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Partner account not found. Please sign in again"));
    }

    private void checkNothingOpen(Long pilotId) {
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
    }

    private void delete(Long pilotId) {
        checkNothingOpen(pilotId);
        Pilot pilot = load(pilotId);
        List<ServiceEnrollment> jobs = jobRepository.findByAssignedPilotIdOrderByCreatedAtDesc(pilotId);
        List<PilotPayout> payouts = payoutRepository.findByPilotIdOrderByCreatedAtDesc(pilotId);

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
        log.info("Account of pilot {} deleted for good", pilotId);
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
