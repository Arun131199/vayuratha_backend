package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    boolean existsAppointmentByAppointmentId(String appointmentId);
    List<Appointment> findByUserId(Long userId);
    long countByStatusNotIn(java.util.List<com.vayurathaEcom.vayuecom.enums.AppointmentStatus> statuses);
}