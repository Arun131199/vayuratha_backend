package com.vayurathaEcom.vayuecom.service.rpto;

import com.vayurathaEcom.vayuecom.DTO.rpto.RptoDtos.RptoRequest;
import com.vayurathaEcom.vayuecom.DTO.rpto.RptoDtos.RptoView;
import com.vayurathaEcom.vayuecom.enitity.RpcBatchSlot;
import com.vayurathaEcom.vayuecom.enitity.Rpto;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import com.vayurathaEcom.vayuecom.repository.RpcBatchSlotRepository;
import com.vayurathaEcom.vayuecom.repository.RpcRepository;
import com.vayurathaEcom.vayuecom.repository.RptoRepository;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Training centres: staff manage them, customers pick one before they pick a batch. */
@Service
@RequiredArgsConstructor
public class RptoService {

    public static final BigDecimal DEFAULT_FEE = new BigDecimal("41300");
    private static final BigDecimal MAX_FEE = new BigDecimal("1000000");
    private static final String FOLDER = "rptos";

    private final RptoRepository rptoRepo;
    private final RpcBatchSlotRepository slotRepo;
    private final RpcRepository enrollRepo;
    private final CloudinaryService cloudinary;

    // ---------- customer ----------

    /** Active centres. Ones without an open batch are listed too, with no next batch date. */
    @Transactional(readOnly = true)
    public List<RptoView> activeRptos() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        Map<Long, List<RpcBatchSlot>> open = slotRepo
                .findByBatchDateGreaterThanEqualAndStatusOrderByBatchDateAsc(today, SlotStatus.AVAILABLE).stream()
                .filter(s -> s.getRpto() != null)
                .collect(Collectors.groupingBy(s -> s.getRpto().getId()));
        return rptoRepo.findByActiveTrueOrderByNameAsc().stream().map(r -> {
            List<RpcBatchSlot> slots = open.getOrDefault(r.getId(), List.of());
            return view(r, slots.size(), slots.isEmpty() ? null : slots.get(0).getBatchDate());
        }).toList();
    }

    public static RptoView view(Rpto r, int batches, LocalDate next) {
        return new RptoView(r.getId(), r.getName(), r.getApprovalNumber(), r.getAddress(), r.getCity(), r.getState(),
                r.getPostalCode(), r.getPhone(), r.getImageUrl(), r.getMapUrl(), r.getLatitude(), r.getLongitude(),
                r.getFee(), r.getInitialAmount(), batches, next);
    }

    // ---------- staff ----------

    @Transactional(readOnly = true)
    public List<Rpto> all() {
        return rptoRepo.findAllByOrderByMainRptoDescNameAsc();
    }

    @Transactional
    public Rpto create(RptoRequest req, MultipartFile image) {
        return save(new Rpto(), req, image);
    }

    @Transactional
    public Rpto update(Long id, RptoRequest req, MultipartFile image) {
        return save(find(id), req, image);
    }

    @Transactional
    public Rpto setActive(Long id, boolean active) {
        Rpto rpto = find(id);
        rpto.setActive(active);
        return rptoRepo.save(rpto);
    }

    @Transactional
    public void delete(Long id) {
        Rpto rpto = find(id);
        if (rpto.isMainRpto()) {
            throw fail(HttpStatus.CONFLICT, "The main RPTO can't be deleted. Make it inactive instead.");
        }
        if (slotRepo.existsByRpto_Id(id) || enrollRepo.existsByRpto_Id(id)) {
            throw fail(HttpStatus.CONFLICT, "This RPTO has batches or students. Make it inactive instead.");
        }
        rptoRepo.delete(rpto);
    }

    /** The RPTO a request is about. No id means the main one. */
    public Rpto resolve(Long id) {
        return id != null ? find(id) : rptoRepo.findFirstByMainRptoTrueOrderByIdAsc()
                .orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "Please add an RPTO first"));
    }

    private Rpto save(Rpto rpto, RptoRequest req, MultipartFile image) {
        BigDecimal fee = req.fee();
        if (fee == null || fee.signum() <= 0 || fee.compareTo(MAX_FEE) > 0 || fee.stripTrailingZeros().scale() > 2) {
            throw fail(HttpStatus.BAD_REQUEST, "Please enter a valid course fee");
        }
        BigDecimal initial = req.initialAmount();
        if (initial != null && (initial.compareTo(BigDecimal.ONE) < 0 || initial.compareTo(fee) >= 0
                || initial.stripTrailingZeros().scale() > 2)) {
            throw fail(HttpStatus.BAD_REQUEST, "Initial payment must be at least ₹1 and less than the full fee");
        }
        Double lat = req.latitude();
        Double lng = req.longitude();
        if ((lat == null) != (lng == null) || (lat != null && (Math.abs(lat) > 90 || Math.abs(lng) > 180))) {
            throw fail(HttpStatus.BAD_REQUEST, "Please enter a valid map location");
        }
        String phone = text(req.phone(), 20, "Phone", false);
        if (phone != null && !phone.matches("\\+?[0-9][0-9 \\-]{5,18}")) {
            throw fail(HttpStatus.BAD_REQUEST, "Please enter a valid phone number");
        }
        rpto.setName(text(req.name(), 150, "RPTO name", true));
        rpto.setApprovalNumber(text(req.approvalNumber(), 100, "Approval number", false));
        rpto.setAddress(text(req.address(), 500, "Address", true));
        rpto.setCity(text(req.city(), 100, "City", true));
        rpto.setState(text(req.state(), 100, "State", false));
        rpto.setPostalCode(text(req.postalCode(), 10, "Pincode", false));
        rpto.setPhone(phone);
        String mapUrl = text(req.mapUrl(), 1000, "Map link", false);
        rpto.setMapUrl(mapUrl == null ? null : MapLinkService.googleMaps(mapUrl).toString());
        rpto.setLatitude(lat);
        rpto.setLongitude(lng);
        rpto.setFee(fee);
        rpto.setInitialAmount(initial);
        if (req.active() != null) {
            rpto.setActive(req.active());
        } else if (rpto.getId() == null) {
            rpto.setActive(true);
        }

        if (image != null && !image.isEmpty()) {
            if (image.getContentType() == null || !image.getContentType().startsWith("image/")) {
                throw fail(HttpStatus.BAD_REQUEST, "The photo must be an image");
            }
            rpto.setImageUrl(cloudinary.uploadFile(image, FOLDER));
        } else if (Boolean.TRUE.equals(req.removeImage())) {
            rpto.setImageUrl(null);
        }
        return rptoRepo.save(rpto);
    }

    private Rpto find(Long id) {
        return rptoRepo.findById(id).orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "RPTO not found"));
    }

    private static String text(String value, int max, String field, boolean required) {
        if (value == null || value.isBlank()) {
            if (required) throw fail(HttpStatus.BAD_REQUEST, field + " is required");
            return null;
        }
        String v = value.trim();
        if (v.length() > max) throw fail(HttpStatus.BAD_REQUEST, field + " can be at most " + max + " characters");
        return v;
    }

    private static ResponseStatusException fail(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
