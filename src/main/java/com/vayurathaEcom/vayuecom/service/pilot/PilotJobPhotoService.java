package com.vayurathaEcom.vayuecom.service.pilot;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.JobPhoto;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotJobPhoto;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.JobPhotoStage;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobPhotoRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Before and after photos of a job, kept as proof of the work. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PilotJobPhotoService {

    private static final int MAX_PER_STAGE = 4;
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final Map<String, String> TYPES = Map.of(
            "image/jpeg", ".jpg", "image/jpg", ".jpg", "image/png", ".png", "image/webp", ".webp");

    private final PilotJobPhotoRepository photoRepository;
    private final PilotJobRepository jobRepository;
    private final PilotAppService appService;
    private final Storage storage;

    @Value("${gcp.storage.bucket-name}")
    private String bucketName;

    @Transactional
    public void upload(Long pilotId, Long jobId, JobPhotoStage stage, MultipartFile file) {
        if (file == null || file.isEmpty()) throw bad("Take a photo to upload");
        if (file.getSize() > MAX_FILE_SIZE) throw bad("The photo must be under 10 MB");
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ENGLISH);
        String ext = TYPES.get(type);
        if (ext == null) throw bad("Upload a JPG, PNG or WEBP photo");

        requireOpen(pilotId, jobId, stage);
        if (photoRepository.countByEnrollmentIdAndPilotIdAndStage(jobId, pilotId, stage) >= MAX_PER_STAGE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You can add up to " + MAX_PER_STAGE + " photos. Remove one first");
        }

        String key = "pilots/jobs/%d/%s_%s%s".formatted(jobId, stage.name().toLowerCase(Locale.ENGLISH), UUID.randomUUID(), ext);
        try {
            storage.create(BlobInfo.newBuilder(BlobId.of(bucketName, key)).setContentType(type).build(), file.getBytes());
        } catch (Exception e) {
            log.error("Job photo upload failed pilot={} job={}: {}", pilotId, jobId, e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Upload failed. Please try again");
        }
        photoRepository.save(PilotJobPhoto.builder().enrollmentId(jobId).pilotId(pilotId).stage(stage).storageKey(key).build());
    }

    @Transactional
    public void remove(Long pilotId, Long jobId, Long photoId) {
        PilotJobPhoto photo = photoRepository.findById(photoId)
                .filter(p -> p.getPilotId().equals(pilotId) && p.getEnrollmentId().equals(jobId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo not found"));
        requireOpen(pilotId, jobId, photo.getStage());
        delete(List.of(photo));
    }

    /** The pilot gave the job back before starting: these photos prove nothing about the work. */
    @Transactional
    public void removeAll(Long pilotId, Long jobId) {
        delete(photoRepository.findByEnrollmentIdAndPilotIdOrderById(jobId, pilotId));
    }

    /** Links work for 12 hours. Only photos of the pilot who has the job. */
    @Transactional(readOnly = true)
    public List<JobPhoto> list(Long pilotId, Long jobId) {
        if (pilotId == null) return List.of();
        return photoRepository.findByEnrollmentIdAndPilotIdOrderById(jobId, pilotId).stream()
                .map(p -> new JobPhoto(p.getId(), p.getStage(), appService.photoUrl(p.getStorageKey()), p.getCreatedAt())).toList();
    }

    public boolean has(Long pilotId, Long jobId, JobPhotoStage stage) {
        return photoRepository.countByEnrollmentIdAndPilotIdAndStage(jobId, pilotId, stage) > 0;
    }

    /** Before photos: at the site, until the job starts. After photos: until it is completed. Proof is fixed after that. */
    private void requireOpen(Long pilotId, Long jobId, JobPhotoStage stage) {
        ServiceEnrollment e = jobRepository.findByIdForUpdate(jobId)
                .filter(x -> Objects.equals(x.getAssignedPilotId(), pilotId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        PilotJobStatus needed = stage == JobPhotoStage.BEFORE ? PilotJobStatus.ARRIVED : PilotJobStatus.IN_PROGRESS;
        if (e.getPilotJobStatus() != needed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, stage == JobPhotoStage.BEFORE
                    ? "Before photos can be changed only after you arrive and before the job starts"
                    : "After photos can be changed only while the job is in progress");
        }
    }

    private void delete(List<PilotJobPhoto> photos) {
        if (photos.isEmpty()) return;
        photoRepository.deleteAll(photos);
        List<String> keys = photos.stream().map(PilotJobPhoto::getStorageKey).toList();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (String key : keys) {
                    try {
                        storage.delete(BlobId.of(bucketName, key));
                    } catch (Exception e) {
                        log.warn("Could not delete job photo {}: {}", key, e.getMessage());
                    }
                }
            }
        });
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
