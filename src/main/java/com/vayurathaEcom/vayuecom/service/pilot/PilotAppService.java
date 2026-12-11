package com.vayurathaEcom.vayuecom.service.pilot;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.razorpay.PaymentLink;
import com.razorpay.RazorpayClient;
import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotDocument;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotTrainingSession;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enums.pilots.*;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotDocumentRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotTrainingSessionRepository;

import com.vayurathaEcom.vayuecom.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class PilotAppService {

    private static final String EMAIL_REGEX = "^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)*\\.[a-zA-Z]{2,}$";
    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final Set<String> DOC_TYPES = Set.of("application/pdf", "image/jpeg", "image/jpg", "image/png", "image/webp");
    private static final Set<String> PHOTO_TYPES = Set.of("image/jpeg", "image/jpg", "image/png", "image/webp");
    private static final List<PilotDocumentType> REQUIRED_DOCS = List.of(PilotDocumentType.values());
    private static final Set<PilotTrainingStatus> SEAT_TAKEN = EnumSet.of(PilotTrainingStatus.BOOKED, PilotTrainingStatus.COMPLETED);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PilotRepository pilotRepository;
    private final PilotDocumentRepository documentRepository;
    private final PilotTrainingSessionRepository sessionRepository;
    private final ServiceRepository serviceRepository;
    private final EmailService emailService;

    private final Storage storage;
    private final RazorpayClient razorpayClient;

    @Value("${gcp.storage.bucket-name}")
    private String bucketName;

    @Value("${pilot.public-base-url:${BACKEND_PUBLIC_URL:}}")
    private String publicBaseUrl;

    @Transactional(readOnly = true)
    public PilotMe me(Long pilotId) {
        return toMe(load(pilotId));
    }

    @Transactional
    public PilotMe updateProfile(Long pilotId, ProfileUpdateRequest req) {
        Pilot p = load(pilotId);
        if (req.fullName() != null) {
            if (req.fullName().isBlank()) throw new IllegalArgumentException("Full name is required");
            p.setFullName(req.fullName().trim());
        }
        if (req.city() != null) p.setCity(trimOrNull(req.city()));
        if (req.area() != null) p.setArea(trimOrNull(req.area()));
        if (req.address() != null) p.setAddress(trimOrNull(req.address()));
        if (req.experienceYears() != null) p.setExperienceYears(Math.max(0, Math.min(60, req.experienceYears())));
        if (req.licenseNumber() != null) p.setLicenseNumber(trimOrNull(req.licenseNumber()));
        if (req.droneModel() != null) p.setDroneModel(trimOrNull(req.droneModel()));
        if (req.bio() != null) p.setBio(trimOrNull(req.bio()));
        if (req.serviceRadiusKm() != null) p.setServiceRadiusKm(Math.max(1, Math.min(200, req.serviceRadiusKm())));
        return toMe(pilotRepository.save(p));
    }

    @Transactional
    public void updatePushToken(Long pilotId, String token) {
        String value = token == null ? null : token.trim();
        if (value != null && !value.matches("^(ExponentPushToken|ExpoPushToken)\\[[A-Za-z0-9_-]+\\]$")) {
            throw new IllegalArgumentException("Invalid Expo push token");
        }
        Pilot p = load(pilotId);
        p.setPushToken(value);
        pilotRepository.save(p);
    }

    @Transactional
    public PilotMe updateLocation(Long pilotId, LocationRequest req) {
        Pilot p = load(pilotId);
        if (req.lat() != null || req.lng() != null) {
            if (req.lat() == null || req.lng() == null) throw new IllegalArgumentException("Send both lat and lng");
            if (req.lat() < -90 || req.lat() > 90 || req.lng() < -180 || req.lng() > 180) throw new IllegalArgumentException("Invalid location");
            p.setLat(req.lat());
            p.setLng(req.lng());
            p.setLocationUpdatedAt(LocalDateTime.now());
        }
        if (req.area() != null && !req.area().isBlank()) p.setArea(req.area().trim());
        if (req.online() != null) {
            if (req.online() && p.getStatus() != PilotStatus.APPROVED) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Go Online is locked until your profile is approved");
            }
            if (req.online() && p.getLat() == null) {
                throw new IllegalArgumentException("Allow location access to go online");
            }
            p.setOnline(req.online());
        }
        return toMe(pilotRepository.save(p));
    }

    @Transactional
    public PilotMe sendEmailVerification(Long pilotId, String rawEmail) {
        String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase();
        if (!email.matches(EMAIL_REGEX)) throw new IllegalArgumentException("Enter a valid email address");
        Pilot p = load(pilotId);
        if (Boolean.TRUE.equals(p.getEmailVerified()) && email.equals(p.getEmail())) return toMe(p);

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        p.setEmail(email);
        p.setEmailVerified(false);
        p.setEmailVerifyTokenHash(PilotAuthService.sha256(token));
        p.setEmailVerifyExpiresAt(LocalDateTime.now().plusHours(24));
        pilotRepository.save(p);

        String link = baseUrl() + "/api/v1/pilot-auth/verify-email?token=" + token;
        String body = """
                <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;padding:24px">
                  <h2 style="color:#0B6E4F;margin:0 0 8px">Verify your email</h2>
                  <p>Hi %s,</p>
                  <p>Tap the button below to verify your email for your Vayuratha Partner account.
                     We'll use it to send training confirmations, job receipts and profile approval updates.</p>
                  <p style="margin:24px 0"><a href="%s" style="background:#0B6E4F;color:#fff;padding:12px 20px;border-radius:8px;text-decoration:none;font-weight:bold">Verify email</a></p>
                  <p style="color:#666;font-size:12px">This link expires in 24 hours. If you didn't request this, ignore this email.</p>
                </div>
                """.formatted(escape(p.getFullName()), link);
        try {
            emailService.sendHtmlEmail(email, "Verify your Vayuratha Partner email", body);
        } catch (Exception e) {
            log.error("Pilot verification email failed for pilot {}: {}", pilotId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not send email. Please try again");
        }
        return toMe(p);
    }


    @Transactional(readOnly = true)
    public List<ServiceOption> serviceOptions() {
        return serviceRepository.findByActiveTrue().stream()
                .map(s -> new ServiceOption(s.getId(), s.getServiceId(), s.getServiceName(),
                        shorten(s.getAboutService(), 90), s.getServiceImage(), s.getCategory()))
                .toList();
    }

    @Transactional
    public PilotMe updateSpecialities(Long pilotId, List<Long> serviceIds) {
        if (serviceIds == null || serviceIds.isEmpty()) throw new IllegalArgumentException("Select at least one service");
        Set<Long> unique = new LinkedHashSet<>(serviceIds);
        List<ServiceEntity> found = serviceRepository.findAllById(unique).stream()
                .filter(s -> !Boolean.FALSE.equals(s.getActive())).toList();
        if (found.size() != unique.size()) throw new IllegalArgumentException("One or more selected services are invalid");
        Pilot p = load(pilotId);
        p.setSpecialities(new ArrayList<>(found));
        return toMe(pilotRepository.save(p));
    }


    @Transactional(readOnly = true)
    public List<DocumentItem> documents(Long pilotId) {
        Map<PilotDocumentType, PilotDocument> byType = new EnumMap<>(PilotDocumentType.class);
        documentRepository.findByPilotId(pilotId).forEach(d -> byType.put(d.getType(), d));
        List<DocumentItem> out = new ArrayList<>();
        for (PilotDocumentType t : PilotDocumentType.values()) {
            PilotDocument d = byType.get(t);
            out.add(d == null
                    ? new DocumentItem(t, false, null, null, null, null)
                    : new DocumentItem(t, true, d.getOriginalName(), d.getContentType(), d.getUploadedAt(), viewUrl(d)));
        }
        return out;
    }

    @Transactional
    public List<DocumentItem> uploadDocument(Long pilotId, PilotDocumentType type, MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose a file to upload");
        if (file.getSize() > MAX_FILE_SIZE) throw new IllegalArgumentException("File must be under 5 MB");
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        boolean photo = type == PilotDocumentType.PROFILE_PHOTO;
        if (!(photo ? PHOTO_TYPES : DOC_TYPES).contains(contentType)) {
            throw new IllegalArgumentException(photo ? "Upload a JPG, PNG or WEBP photo" : "Upload a PDF, JPG, PNG or WEBP file");
        }

        Pilot p = load(pilotId);
        if (!photo && p.getKycStatus() == PilotKycStatus.VERIFIED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Your documents are already verified");
        }

        String original = file.getOriginalFilename() == null ? (photo ? "photo.jpg" : "document") : file.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.')) : "";
        String folder = photo ? "pilots/profile/%d/" : "pilots/kyc/%d/";
        String storageKey = folder.formatted(pilotId) + type.name().toLowerCase() + "_" + UUID.randomUUID() + ext;
        try {
            storage.create(BlobInfo.newBuilder(BlobId.of(bucketName, storageKey)).setContentType(contentType).build(), file.getBytes());
        } catch (Exception e) {
            log.error("Pilot document upload failed pilot={} type={}: {}", pilotId, type, e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Upload failed. Please try again");
        }
        if (photo) p.setProfileImage(storageKey);

        PilotDocument doc = documentRepository.findByPilotIdAndType(pilotId, type)
                .orElseGet(() -> PilotDocument.builder().pilotId(pilotId).type(type).build());
        String oldKey = doc.getStorageKey();
        doc.setStorageKey(storageKey);
        doc.setContentType(contentType);
        doc.setOriginalName(file.getOriginalFilename());
        documentRepository.save(doc);

        if (oldKey != null && !oldKey.startsWith("http")) {
            try { storage.delete(BlobId.of(bucketName, oldKey)); } catch (Exception ignored) { }
        }

        long uploaded = documentRepository.findByPilotId(pilotId).size();
        if (uploaded >= REQUIRED_DOCS.size()
                && (p.getKycStatus() == PilotKycStatus.NOT_SUBMITTED || p.getKycStatus() == PilotKycStatus.REJECTED)) {
            p.setKycStatus(PilotKycStatus.SUBMITTED);
            p.setKycNote(null);
        }
        pilotRepository.save(p);
        return documents(pilotId);
    }

    public String viewUrl(PilotDocument d) {
        return signedUrl(d.getStorageKey(), 15);
    }

    public String photoUrl(String key) {
        if (key == null || key.isBlank()) return null;
        if (key.startsWith("http")) return key; // pazhaya Cloudinary photo
        return signedUrl(key, 12 * 60);
    }

    private String signedUrl(String key, long minutes) {
        if (key == null || key.isBlank()) return null;
        if (key.startsWith("http")) return key;
        try {
            URL url = storage.signUrl(BlobInfo.newBuilder(BlobId.of(bucketName, key)).build(),
                    minutes, TimeUnit.MINUTES, Storage.SignUrlOption.withV4Signature());
            return url.toString();
        } catch (Exception e) {
            log.warn("Could not sign URL for {}: {}", key, e.getMessage());
            return null;
        }
    }

    @Transactional(readOnly = true)
    public TrainingOverview training(Long pilotId) {
        Pilot p = load(pilotId);
        List<TrainingSessionItem> sessions = sessionRepository
                .findByActiveTrueAndStartsAtAfterOrderByStartsAtAsc(LocalDateTime.now())
                .stream().map(this::toSessionItem).toList();
        return new TrainingOverview(trainingSummary(p), sessions);
    }

    @Transactional
    public PaymentLinkResponse bookTraining(Long pilotId, Long sessionId) {
        Pilot p = load(pilotId);
        if (p.getKycStatus() == PilotKycStatus.NOT_SUBMITTED || p.getKycStatus() == PilotKycStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Upload all your documents before booking training");
        }
        if (SEAT_TAKEN.contains(p.getTrainingStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Training already booked");
        }
        PilotTrainingSession s = sessionRepository.findById(sessionId == null ? -1L : sessionId)
                .filter(x -> Boolean.TRUE.equals(x.getActive()) && x.getStartsAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Training session not available"));
        if (seatsLeft(s) <= 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "This training batch is full. Pick another date");

        // Adhe session ku already link irundha, adhaiye thirumba kudu
        if (p.getTrainingStatus() == PilotTrainingStatus.PAYMENT_PENDING
                && Objects.equals(p.getTrainingSessionId(), s.getId())
                && p.getTrainingPaymentLinkUrl() != null) {
            PilotTrainingStatus st = refreshPayment(p);
            if (st == PilotTrainingStatus.PAYMENT_PENDING) return new PaymentLinkResponse(p.getTrainingPaymentLinkUrl(), st);
            if (st == PilotTrainingStatus.BOOKED) return new PaymentLinkResponse(null, st);
        }

        try {
            long paise = s.getFee().setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
            JSONObject req = new JSONObject();
            req.put("amount", paise);
            req.put("currency", "INR");
            req.put("accept_partial", false);
            req.put("reference_id", "PTR-" + p.getId() + "-" + System.currentTimeMillis());
            req.put("description", s.getTitle());
            JSONObject customer = new JSONObject();
            customer.put("name", p.getFullName());
            customer.put("contact", "+91" + p.getMobile());
            if (p.getEmail() != null) customer.put("email", p.getEmail());
            req.put("customer", customer);
            JSONObject notify = new JSONObject();
            notify.put("sms", false);
            notify.put("email", false);
            req.put("notify", notify);
            req.put("reminder_enable", false);
            JSONObject notes = new JSONObject();
            notes.put("pilotId", String.valueOf(p.getId()));
            notes.put("trainingSessionId", String.valueOf(s.getId()));
            req.put("notes", notes);

            PaymentLink link = razorpayClient.paymentLink.create(req);
            p.setTrainingSessionId(s.getId());
            p.setTrainingStatus(PilotTrainingStatus.PAYMENT_PENDING);
            p.setTrainingPaymentLinkId(link.get("id"));
            p.setTrainingPaymentLinkUrl(link.get("short_url"));
            pilotRepository.save(p);
            return new PaymentLinkResponse(p.getTrainingPaymentLinkUrl(), p.getTrainingStatus());
        } catch (Exception e) {
            log.error("Training payment link failed for pilot {}: {}", pilotId, e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not start payment. Please try again");
        }
    }

    @Transactional
    public TrainingOverview refreshTrainingPayment(Long pilotId) {
        Pilot p = load(pilotId);
        if (p.getTrainingStatus() == PilotTrainingStatus.PAYMENT_PENDING) {
            refreshPayment(p);
        }
        return training(pilotId);
    }

    private PilotTrainingStatus refreshPayment(Pilot p) {
        if (p.getTrainingPaymentLinkId() == null) return p.getTrainingStatus();
        try {
            PaymentLink link = razorpayClient.paymentLink.fetch(p.getTrainingPaymentLinkId());
            String status = link.get("status");
            if ("paid".equalsIgnoreCase(status)) {
                Object paid = link.get("amount_paid");
                long paise = paid instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(paid));
                p.setTrainingAmountPaid(BigDecimal.valueOf(paise).movePointLeft(2));
                p.setTrainingPaidAt(LocalDateTime.now());
                p.setTrainingStatus(PilotTrainingStatus.BOOKED);
                try {
                    Object payments = link.get("payments");
                    if (payments instanceof JSONArray arr && arr.length() > 0) {
                        p.setTrainingPaymentId(arr.getJSONObject(arr.length() - 1).optString("payment_id", null));
                    }
                } catch (Exception ignored) { }
                pilotRepository.save(p);
                log.info("Pilot {} training paid: link={}", p.getId(), p.getTrainingPaymentLinkId());
            } else if ("expired".equalsIgnoreCase(status) || "cancelled".equalsIgnoreCase(status)) {
                p.setTrainingStatus(PilotTrainingStatus.NOT_BOOKED);
                p.setTrainingPaymentLinkId(null);
                p.setTrainingPaymentLinkUrl(null);
                pilotRepository.save(p);
            }
        } catch (Exception e) {
            log.warn("Could not refresh training payment for pilot {}: {}", p.getId(), e.getMessage());
        }
        return p.getTrainingStatus();
    }

    public PilotMe toMe(Pilot p) {
        int docs = documentRepository.findByPilotId(p.getId()).size();
        List<SpecialityItem> specialities = p.getSpecialities().stream()
                .map(s -> new SpecialityItem(s.getId(), s.getServiceName(), s.getServiceImage())).toList();
        return new PilotMe(
                p.getId(), p.getFullName(), p.getMobile(), p.getEmail(), p.getEmailVerified(),
                p.getCity(), p.getArea(), p.getAddress(), photoUrl(p.getProfileImage()),
                p.getExperienceYears(), p.getLicenseNumber(), p.getDroneModel(), p.getBio(),
                p.getServiceRadiusKm(), p.getLat(), p.getLng(),
                p.getStatus(), p.getAdminNote(), p.getKycStatus(), p.getKycNote(),
                p.getOnline(), p.getRating(), p.getRatingCount(), p.getCompletedJobs(),
                specialities, docs, REQUIRED_DOCS.size(), trainingSummary(p),
                nextStep(p, docs, specialities.size())
        );
    }

    static String nextStep(Pilot p, int docs, int specialities) {
        if (!Boolean.TRUE.equals(p.getEmailVerified())) return "EMAIL";
        if (specialities == 0) return "SERVICES";
        if (docs < REQUIRED_DOCS.size()) return "DOCUMENTS";
        if (p.getStatus() == PilotStatus.APPROVED) return "HOME";
        if (p.getStatus() == PilotStatus.PENDING && p.getTrainingStatus() == PilotTrainingStatus.COMPLETED) return "REVIEW";
        return "VERIFICATION";
    }

    private TrainingSummary trainingSummary(Pilot p) {
        TrainingSessionItem session = p.getTrainingSessionId() == null ? null
                : sessionRepository.findById(p.getTrainingSessionId()).map(this::toSessionItem).orElse(null);
        return new TrainingSummary(p.getTrainingStatus(), session, p.getTrainingAmountPaid(),
                p.getTrainingPaidAt(), p.getTrainingCompletedAt(), p.getAssessmentScore());
    }

    TrainingSessionItem toSessionItem(PilotTrainingSession s) {
        return new TrainingSessionItem(s.getId(), s.getTitle(), s.getDescription(), s.getStartsAt(),
                s.getVenue(), s.getFee(), seatsLeft(s));
    }

    private int seatsLeft(PilotTrainingSession s) {
        long taken = pilotRepository.countByTrainingSessionIdAndTrainingStatusIn(s.getId(), SEAT_TAKEN);
        int cap = s.getCapacity() == null ? 30 : s.getCapacity();
        return (int) Math.max(0, cap - taken);
    }

    Pilot load(Long pilotId) {
        return pilotRepository.findWithSpecialitiesById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Partner account not found. Please sign in again"));
    }

    private String baseUrl() {
        if (publicBaseUrl != null && !publicBaseUrl.isBlank()) return publicBaseUrl.replaceAll("/+$", "");
        return ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
    }

    private static String shorten(String s, int max) {
        if (s == null) return null;
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max - 1).trim() + "…";
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String trimOrNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}