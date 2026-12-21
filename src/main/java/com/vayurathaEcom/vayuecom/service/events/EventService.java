package com.vayurathaEcom.vayuecom.service.events;

import com.vayurathaEcom.vayuecom.DTO.events.EventDtos.BookingRequest;
import com.vayurathaEcom.vayuecom.DTO.events.EventDtos.EventRequest;
import com.vayurathaEcom.vayuecom.enitity.events.EventBookings;
import com.vayurathaEcom.vayuecom.enitity.events.EventShow;

import java.util.List;
import java.util.Map;

public interface EventService {
    /** What the app needs to decide whether to show the Events tab. */
    Map<String, Object> getPublicConfig();
    boolean setEventsTabEnabled(boolean enabled);

    /** Published, active events whose date has not passed. */
    List<EventShow> listPublishedEvents();
    List<EventShow> listAllEvents();
    EventShow createEvent(EventRequest request);
    EventShow updateEvent(Long id, EventRequest request);
    EventShow updateEventStatus(Long id, String status, Boolean active);
    void deleteEvent(Long id);

    EventBookings bookEvent(BookingRequest request);
    List<EventBookings> myBookings();
    List<EventBookings> listAllBookings();
    EventBookings updateBookingStatus(Long id, String status);
}
