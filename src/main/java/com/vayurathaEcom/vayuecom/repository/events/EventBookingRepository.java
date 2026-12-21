package com.vayurathaEcom.vayuecom.repository.events;

import com.vayurathaEcom.vayuecom.enitity.events.EventBookings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventBookingRepository extends JpaRepository<EventBookings,Long> {
    List<EventBookings> findByEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    List<EventBookings> findAllByOrderByCreatedAtDesc();
    List<EventBookings> findByUserIdOrderByCreatedAtDesc(Long userId);
    boolean existsByEventId(Long eventId);
}
