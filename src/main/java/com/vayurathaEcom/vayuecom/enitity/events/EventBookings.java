package com.vayurathaEcom.vayuecom.enitity.events;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "event_bookings",schema = "ecom")
public class EventBookings {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String bookingCode;

    @Column(nullable = false)
    private Long eventId;

    private Long userId;

    @Column(nullable = false)
    private String fullName;

    private String email;

    @Column(nullable = false)
    private String mobileNumber;

    private String eventDate;
    private String slotTime;
    private String venue;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private String status; // REQUESTED, CONFIRMED, CANCELLED

    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (status == null || status.isBlank()) status = "REQUESTED";
    }

}
