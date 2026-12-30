package com.vayurathaEcom.vayuecom.serviceImpl.events;

import com.vayurathaEcom.vayuecom.DTO.events.EventDtos.BookingRequest;
import com.vayurathaEcom.vayuecom.DTO.events.EventDtos.EventRequest;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enitity.events.AppConfig;
import com.vayurathaEcom.vayuecom.enitity.events.EventBookings;
import com.vayurathaEcom.vayuecom.enitity.events.EventShow;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.repository.events.AppConfigRepository;
import com.vayurathaEcom.vayuecom.repository.events.EventBookingRepository;
import com.vayurathaEcom.vayuecom.repository.events.EventShowRepository;
import com.vayurathaEcom.vayuecom.security.AccessGuard;
import com.vayurathaEcom.vayuecom.service.events.EventService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EventServiceImpl implements EventService {

    private static final Set<String> CATEGORIES = Set.of("LIGHT_SHOW", "SWARM_DISPLAY", "EXPO_DEMO");
    private static final Set<String> EVENT_STATUSES = Set.of("DRAFT", "PUBLISHED", "CLOSED");
    private static final Set<String> BOOKING_STATUSES = Set.of("REQUESTED", "CONFIRMED", "CANCELLED");
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"));

    private final AppConfigRepository appConfigRepository;
    private final EventShowRepository eventShowRepository;
    private final EventBookingRepository eventBookingRepository;
    private final UserRepository userRepository;
    private final AccessGuard accessGuard;

    // ---------- Events tab switch ----------

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getPublicConfig() {
        AppConfig cfg = appConfigRepository.findFirstByOrderByIdAsc().orElseGet(AppConfig::new);
        return Map.of(
                "eventsTabEnabled", Boolean.TRUE.equals(cfg.getEventTabEnabled()),
                "minCustomerBuild", cfg.getMinCustomerBuild() == null ? 0 : cfg.getMinCustomerBuild(),
                "minPilotBuild", cfg.getMinPilotBuild() == null ? 0 : cfg.getMinPilotBuild(),
                "companyAddress", cfg.getCompanyAddress() == null ? AppConfig.DEFAULT_ADDRESS : cfg.getCompanyAddress(),
                "activeEventsCount", listPublishedEvents().size());
    }

    @Override
    public boolean setEventsTabEnabled(boolean enabled) {
        AppConfig cfg = appConfigRepository.findFirstByOrderByIdAsc().orElseGet(AppConfig::new);
        cfg.setEventTabEnabled(enabled);
        return Boolean.TRUE.equals(appConfigRepository.save(cfg).getEventTabEnabled());
    }

    // ---------- Events ----------

    @Override
    @Transactional(readOnly = true)
    public List<EventShow> listPublishedEvents() {
        LocalDate today = LocalDate.now(IST);
        return eventShowRepository.findByStatusAndActiveTrueOrderByIdDesc("PUBLISHED").stream()
                .filter(ev -> {
                    LocalDate date = parseDate(ev.getEventDate());
                    return date == null || !date.isBefore(today);
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventShow> listAllEvents() {
        return eventShowRepository.findAllByOrderByIdDesc();
    }

    @Override
    public EventShow createEvent(EventRequest req) {
        EventShow show = new EventShow();
        apply(show, req);
        return eventShowRepository.save(show);
    }

    @Override
    public EventShow updateEvent(Long id, EventRequest req) {
        EventShow show = findEvent(id);
        apply(show, req);
        return eventShowRepository.save(show);
    }

    @Override
    public EventShow updateEventStatus(Long id, String status, Boolean active) {
        EventShow show = findEvent(id);
        if (status != null && !status.isBlank()) show.setStatus(oneOf(status, EVENT_STATUSES, "status"));
        if (active != null) show.setActive(active);
        return eventShowRepository.save(show);
    }

    @Override
    public void deleteEvent(Long id) {
        EventShow show = findEvent(id);
        if (eventBookingRepository.existsByEventId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This event has bookings. Close it instead of deleting, so the bookings stay.");
        }
        eventShowRepository.delete(show);
    }

    // ---------- Bookings ----------

    @Override
    public EventBookings bookEvent(BookingRequest req) {
        Long userId = accessGuard.requireMobileUserId();
        EventShow show = eventShowRepository.findById(req.eventId()).orElse(null);
        boolean open = show != null && listPublishedEvents().stream().anyMatch(ev -> ev.getId().equals(show.getId()));
        if (!open) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This event is not open for booking right now");
        }
        String mobile = req.mobileNumber().replaceAll("\\D", "");
        if (!mobile.matches("[6-9]\\d{9}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid 10-digit mobile number");
        }
        User user = userRepository.findById(userId).orElse(null);
        String name = user != null && user.getName() != null && !user.getName().isBlank() ? user.getName().trim() : "Customer";

        EventBookings booking = EventBookings.builder()
                .bookingCode("EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .eventId(show.getId())
                .userId(userId)
                .fullName(name)
                .email(user != null ? user.getEmail() : accessGuard.mobileEmail())
                .mobileNumber(mobile)
                .eventDate(show.getEventDate())
                .slotTime(show.getSlotTime())
                .venue(blankToNull(req.venue()) != null ? req.venue().trim() : show.getVenue())
                .notes(blankToNull(req.notes()))
                .status("REQUESTED")
                .build();
        return eventBookingRepository.save(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventBookings> myBookings() {
        return eventBookingRepository.findByUserIdOrderByCreatedAtDesc(accessGuard.requireMobileUserId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventBookings> listAllBookings() {
        return eventBookingRepository.findAllByOrderByCreatedAtDesc();
    }

    @Override
    public EventBookings updateBookingStatus(Long id, String status) {
        EventBookings booking = eventBookingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event booking not found"));
        booking.setStatus(oneOf(status, BOOKING_STATUSES, "status"));
        return eventBookingRepository.save(booking);
    }

    // ---------- helpers ----------

    private EventShow findEvent(Long id) {
        return eventShowRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
    }

    private void apply(EventShow show, EventRequest req) {
        show.setTitle(req.title().trim());
        show.setSubtitle(blankToNull(req.subtitle()));
        show.setCategory(oneOf(req.category(), CATEGORIES, "category"));
        show.setEventDate(req.eventDate().trim());
        show.setSlotTime(req.slotTime().trim());
        show.setVenue(req.venue().trim());
        show.setCity(blankToNull(req.city()));
        show.setStartingPrice(req.startingPrice());
        show.setBannerUrl(blankToNull(req.bannerUrl()));
        show.setStatus(req.status() == null || req.status().isBlank() ? "PUBLISHED" : oneOf(req.status(), EVENT_STATUSES, "status"));
        show.setActive(req.active() == null || req.active());
    }

    private static String oneOf(String value, Set<String> allowed, String field) {
        String v = value == null ? "" : value.trim().toUpperCase();
        if (!allowed.contains(v)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + field + ": " + value);
        }
        return v;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Dates are stored as text. Unknown formats count as "no date", so the event stays visible. */
    private static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) return null;
        for (DateTimeFormatter f : DATE_FORMATS) {
            try {
                return LocalDate.parse(text.trim(), f);
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        return null;
    }
}
