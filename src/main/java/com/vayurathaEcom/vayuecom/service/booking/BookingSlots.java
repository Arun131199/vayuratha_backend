package com.vayurathaEcom.vayuecom.service.booking;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The start times a customer can choose, the same for a new booking and for a date change. */
@Component
public class BookingSlots {
    private final List<String> times;

    public BookingSlots(@Value("${booking.slots.first:06:00}") String first,
                        @Value("${booking.slots.last:18:00}") String last,
                        @Value("${booking.slots.step-minutes:30}") int stepMinutes) {
        int from = LocalTime.parse(first).toSecondOfDay() / 60;
        int to = LocalTime.parse(last).toSecondOfDay() / 60;
        if (stepMinutes < 1 || to < from) throw new IllegalStateException("Check the booking.slots.* settings");
        DateTimeFormatter format = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);
        List<String> list = new ArrayList<>();
        for (int m = from; m <= to; m += stepMinutes) list.add(LocalTime.of(m / 60, m % 60).format(format));
        times = List.copyOf(list);
    }

    /** "06:00 AM", "06:30 AM", ... */
    public List<String> times() {
        return times;
    }
}
