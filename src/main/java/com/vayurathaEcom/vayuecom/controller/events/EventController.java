package com.vayurathaEcom.vayuecom.controller.events;

import com.vayurathaEcom.vayuecom.DTO.events.EventDtos.BookingRequest;
import com.vayurathaEcom.vayuecom.DTO.events.EventDtos.EventRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.events.EventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Special events. Public and customer paths live under /api/v1/events,
 * dashboard paths under /api/v1/admin/events (EVENT_* permissions in SecurityConfig).
 */
@RestController
@RequiredArgsConstructor
public class EventController {
    private final EventService eventService;

    private static <T> ApiResponseDto<T> ok(String message, T data) {
        return ApiResponseDto.<T>builder().success(true).statusCode(200).message(message).data(data).build();
    }

    private static <T> ResponseEntity<ApiResponseDto<T>> created(String message, T data) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.<T>builder().success(true).statusCode(201).message(message).data(data).build());
    }

    // ---------- customer app ----------

    @GetMapping("/api/v1/events/published")
    public ApiResponseDto<?> publishedEvents() {
        return ok("Events fetched", eventService.listPublishedEvents());
    }

    @PostMapping("/api/v1/events/bookings")
    public ResponseEntity<? extends ApiResponseDto<?>> book(@Valid @RequestBody BookingRequest request) {
        return created("Special event booking submitted", eventService.bookEvent(request));
    }

    @GetMapping("/api/v1/events/bookings/my")
    public ApiResponseDto<?> myBookings() {
        return ok("Event bookings fetched", eventService.myBookings());
    }

    // ---------- admin dashboard ----------

    @PutMapping("/api/v1/admin/events/tab")
    public ApiResponseDto<?> setEventsTab(@RequestParam boolean enabled) {
        return ok("Events tab visibility updated", Map.of("eventsTabEnabled", eventService.setEventsTabEnabled(enabled)));
    }

    @GetMapping("/api/v1/admin/events")
    public ApiResponseDto<?> allEvents() {
        return ok("Events fetched", eventService.listAllEvents());
    }

    @PostMapping("/api/v1/admin/events")
    public ResponseEntity<? extends ApiResponseDto<?>> createEvent(@Valid @RequestBody EventRequest request) {
        return created("Special event created", eventService.createEvent(request));
    }

    @PutMapping("/api/v1/admin/events/{id}")
    public ApiResponseDto<?> updateEvent(@PathVariable Long id, @Valid @RequestBody EventRequest request) {
        return ok("Event updated", eventService.updateEvent(id, request));
    }

    @PatchMapping("/api/v1/admin/events/{id}/status")
    public ApiResponseDto<?> updateStatus(@PathVariable Long id,
                                          @RequestParam(required = false) String status,
                                          @RequestParam(required = false) Boolean active) {
        return ok("Event updated", eventService.updateEventStatus(id, status, active));
    }

    @DeleteMapping("/api/v1/admin/events/{id}")
    public ApiResponseDto<?> deleteEvent(@PathVariable Long id) {
        eventService.deleteEvent(id);
        return ok("Event deleted", null);
    }

    @GetMapping("/api/v1/admin/events/bookings")
    public ApiResponseDto<?> allBookings() {
        return ok("Event bookings fetched", eventService.listAllBookings());
    }

    @PatchMapping("/api/v1/admin/events/bookings/{id}/status")
    public ApiResponseDto<?> updateBookingStatus(@PathVariable Long id, @RequestParam String status) {
        return ok("Booking status updated", eventService.updateBookingStatus(id, status));
    }
}
