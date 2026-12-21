package com.vayurathaEcom.vayuecom.DTO.events;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class EventDtos {
    private EventDtos() {}

    /** Create or edit a special event from the dashboard. */
    public record EventRequest(
            @NotBlank @Size(max = 150) String title,
            @Size(max = 250) String subtitle,
            @NotBlank String category,
            @NotBlank String eventDate,
            @NotBlank @Size(max = 40) String slotTime,
            @NotBlank @Size(max = 200) String venue,
            @Size(max = 100) String city,
            @PositiveOrZero BigDecimal startingPrice,
            @Size(max = 1000) String bannerUrl,
            String status,
            Boolean active
    ) {}

    /** A customer's booking request from the app. Name, email and user id come from the login. */
    public record BookingRequest(
            @NotNull Long eventId,
            @NotBlank @Size(max = 15) String mobileNumber,
            @Size(max = 200) String venue,
            @Size(max = 1000) String notes
    ) {}
}
