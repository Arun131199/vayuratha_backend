package com.vayurathaEcom.vayuecom.service;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageException;
import com.vayurathaEcom.vayuecom.DTO.response.CertificateResponse;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.RpcRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.security.AccessGuard;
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

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** An RPC student's papers (uploaded in the app) and the RPC certificate (added by staff). */
@Slf4j
@Service
@RequiredArgsConstructor
public class RpcFileService {

    public static final String CERTIFICATE = "certificate", TENTH = "tenth-marksheet", AADHAAR = "aadhaar", PASSPORT = "passport";
    private static final Map<String, String> LABELS = new LinkedHashMap<>();
    static {
        LABELS.put(CERTIFICATE, "RPC Certificate");
        LABELS.put(TENTH, "10th Marksheet");
        LABELS.put(AADHAAR, "Aadhaar Card");
        LABELS.put(PASSPORT, "Passport / Voter ID / Driving License");
    }
    private static final long MAX_BYTES = 5 * 1024 * 1024;
    private static final int LINK_HOURS = 6;

    private final RpcRepository rpcs;
    private final UserRepository users;
    private final AccessGuard guard;
    private final CloudinaryService cloudinary;
    private final Storage storage;

    @Value("${gcp.storage.bucket-name}")
    private String bucket;

    /** enrollmentId: the booking that holds this file. */
    public record Doc(String type, String label, String enrollmentId) {}

    /** One student's papers. from: pass it as savedFrom to use them in a new application. */
    public record MyDocuments(String from, String studentName, LocalDateTime addedAt, List<Doc> documents) {}

    // ---- the customer's own files

    /**
     * Each student once, with the newest file of every kind, however many times they applied.
     * Only bookings made from this account: an email typed in a form is not enough to open someone's Aadhaar.
     */
    @Transactional(readOnly = true)
    public List<MyDocuments> mine() {
        Map<String, List<RpcEnroll>> byStudent = rpcs.findByUserIdOrderByCreatedAtDesc(guard.requireMobileUserId()).stream()
                .collect(Collectors.groupingBy(e -> nameKey(e.getUsername()), LinkedHashMap::new, Collectors.toList()));
        return byStudent.values().stream().map(list -> {
            Map<String, Doc> newest = new LinkedHashMap<>();
            for (String type : LABELS.keySet()) {
                list.stream().filter(e -> has(stored(e, type))).findFirst()
                        .ifPresent(e -> newest.put(type, new Doc(type, LABELS.get(type), e.getEnrollmentId())));
            }
            return new MyDocuments(list.getFirst().getEnrollmentId(), list.getFirst().getUsername(), list.getFirst().getCreatedAt(), List.copyOf(newest.values()));
        }).filter(d -> !d.documents().isEmpty()).toList();
    }

    /** The saved address of this student's newest file, for a new application. Null when there is none. */
    @Transactional(readOnly = true)
    public String savedFile(String from, String type) {
        List<RpcEnroll> mine = rpcs.findByUserIdOrderByCreatedAtDesc(guard.requireMobileUserId());
        String student = mine.stream().filter(e -> e.getEnrollmentId().equals(from)).map(e -> nameKey(e.getUsername())).findFirst().orElse(null);
        return mine.stream().filter(e -> nameKey(e.getUsername()).equals(student)).map(e -> stored(e, type)).filter(RpcFileService::has).findFirst().orElse(null);
    }

    private static String nameKey(String name) {
        return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public byte[] openMine(String enrollmentId, String type) {
        Long me = guard.requireMobileUserId();
        byte[] data = rpcs.findByEnrollmentId(enrollmentId).filter(e -> me.equals(e.getUserId())).map(e -> read(e, type)).orElse(null);
        if (data == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This document is no longer available");
        return data;
    }

    private static boolean has(String s) {
        return s != null && !s.isBlank();
    }

    /** Null when there is no such file. */
    public byte[] read(RpcEnroll e, String type) {
        String where = stored(e, type);
        if (!has(where)) return null;
        return CERTIFICATE.equals(type) ? storage.readAllBytes(BlobId.of(bucket, where)) : cloudinary.readDocument(where);
    }

    private static String stored(RpcEnroll e, String type) {
        return switch (type) {
            case CERTIFICATE -> e.getCertificateKey();
            case TENTH -> e.getTenthMarksheetUrl();
            case AADHAAR -> e.getAadhaarCardUrl();
            case PASSPORT -> e.getPassportUrl();
            default -> null;
        };
    }

    /** For "My Certifications" in the app. */
    @Transactional(readOnly = true)
    public List<CertificateResponse> certificatesOf(Long userId) {
        String email = users.findById(userId).map(User::getEmail).orElse(null);
        return rpcs.findCertified(userId, email).stream().map(e -> CertificateResponse.builder()
                .enrollmentId(e.getEnrollmentId())
                .studentName(e.getUsername())
                .courseName("Remote Pilot Certificate (RPC)")
                .courseCode("RPC")
                .certificateUrl(link(e.getCertificateKey()))
                .completedAt(e.getCertificateAddedAt())
                .issuedAt(e.getCertificateAddedAt())
                .build()).toList();
    }

    // ---- staff

    @Transactional
    public void addCertificate(Long id, MultipartFile file) {
        RpcEnroll e = load(id);
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException ex) {
            throw bad("The file could not be read. Please choose it again");
        }
        if (data.length == 0) throw bad("Choose the certificate file");
        if (data.length > MAX_BYTES) throw bad("The certificate can be 5 MB at most");
        String type = typeOf(data);
        String ext = switch (type) {
            case "application/pdf" -> "pdf";
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            default -> throw bad("Only PDF, JPG and PNG files can be used");
        };
        String key = "rpc-certificates/" + UUID.randomUUID() + "." + ext, old = e.getCertificateKey();
        try {
            storage.create(BlobInfo.newBuilder(BlobId.of(bucket, key)).setContentType(type).build(), data);
        } catch (StorageException ex) {
            log.error("RPC certificate upload to the bucket failed: {}", ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The file could not be uploaded. Please try again");
        }
        e.setCertificateKey(key);
        e.setCertificateAddedAt(LocalDateTime.now(ZoneId.of("Asia/Kolkata")));
        rpcs.save(e);
        // keep exactly one file: the new one when this is saved, the old one when it is not
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                delete(status == STATUS_COMMITTED ? old : key);
            }
        });
    }

    @Transactional
    public void removeCertificate(Long id) {
        RpcEnroll e = load(id);
        String old = e.getCertificateKey();
        e.setCertificateKey(null);
        e.setCertificateAddedAt(null);
        rpcs.save(e);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                delete(old);
            }
        });
    }

    private void delete(String key) {
        if (key == null) return;
        try {
            storage.delete(BlobId.of(bucket, key));
        } catch (StorageException ex) {
            log.warn("Old RPC certificate {} could not be deleted: {}", key, ex.getMessage());
        }
    }

    private String link(String key) {
        return storage.signUrl(BlobInfo.newBuilder(BlobId.of(bucket, key)).build(), LINK_HOURS, TimeUnit.HOURS,
                Storage.SignUrlOption.withV4Signature()).toString();
    }

    private RpcEnroll load(Long id) {
        return rpcs.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enrollment not found"));
    }

    /** The type comes from the file itself, not from its name. */
    public static String typeOf(byte[] b) {
        if (b.length > 4) {
            if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "image/jpeg";
            if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
            if (b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') return "application/pdf";
        }
        return "application/octet-stream";
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
