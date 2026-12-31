package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.AppointmentRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.AppointmentResponse;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.enitity.Appointment;
import com.vayurathaEcom.vayuecom.enums.AppointmentStatus;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import com.vayurathaEcom.vayuecom.repository.AppointmentRepository;
import com.vayurathaEcom.vayuecom.service.AppointmentService;
import com.vayurathaEcom.vayuecom.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppointmentServiceImpl implements AppointmentService {

    private final AppointmentRepository repository;
    private final FileExportImportService fileService;
    private final EmailService emailService;
    private final com.vayurathaEcom.vayuecom.repository.UserRepository pushUserRepository;
    private final com.vayurathaEcom.vayuecom.service.ExpoPushService expoPushService;
    private final com.vayurathaEcom.vayuecom.repository.ArchivedRecordRepository archivedRecordRepository;

    private String generateAppointmentId() {
        long count = repository.count() + 1;
        String id;
        do {
            id = String.format("APT%04d", count);
            count++;
        } while (repository.existsAppointmentByAppointmentId(id));
        return id;
    }

    @Override
    @Transactional
    public ApiResponseDto<?> createAppointment(AppointmentRequest request) {
        Appointment appointment = Appointment.builder()
                .appointmentId(generateAppointmentId())
                .userId(request.getUserId())
                .fullName(request.getFullName())
                .email(request.getEmail())
                .mobile(request.getMobile())
                .service(request.getService())
                .address(request.getAddress())
                .appointmentDate(request.getAppointmentDate())
                .appointmentTime(request.getAppointmentTime())
                .status(AppointmentStatus.PENDING)
                .build();

        Appointment saved = repository.save(appointment);
        try {
            emailService.sendEmail(
                    saved.getEmail(),
                    "Appointment Booked — " + saved.getService(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.appointmentBooked(saved.getFullName(), saved.getService(), saved.getAppointmentDate(), saved.getAppointmentTime())
            );
        } catch (Exception e) {
            log.error("Failed to send appointment-booked email: {}", e.getMessage());
        }
        log.info("Appointment created: {}", saved.getAppointmentId());

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("Appointment booked successfully! Our team will contact you shortly")
                .data(toResponse(saved))
                .build();
    }

    @Override
    public ApiResponseDto<?> getAllAppointments() {
        List<Appointment> appointments = repository.findAll().stream()
                .sorted(java.util.Comparator.comparing(Appointment::getId))
                .toList();
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Appointments fetched successfully")
                .data(appointments.stream().map(this::toResponse).toList())
                .build();
    }

    @Override
    public ApiResponseDto<?> getAppointmentById(Long id) {
        Appointment appointment = repository.findById(id).orElse(null);
        if (appointment == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Appointment not found")
                    .build();
        }
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Appointment found")
                .data(toResponse(appointment))
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateStatus(Long id, AppointmentStatus status, String remarks) {
        Appointment appointment = repository.findById(id).orElse(null);
        if (appointment == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Appointment not found")
                    .build();
        }
        AppointmentStatus oldStatus = appointment.getStatus();
        com.vayurathaEcom.vayuecom.util.StatusRules.check(com.vayurathaEcom.vayuecom.util.StatusRules.APPOINTMENT, oldStatus, status);
        if (oldStatus != status && appointment.getUserId() != null) {
            pushUserRepository.findById(appointment.getUserId())
                    .ifPresent(user ->
                            expoPushService.sendPushNotification(
                                    user.getPushToken(),
                                    "Appointment Update",
                                    "Your appointment "
                                            + appointment.getAppointmentId()
                                            + " is now "
                                            + status.name().replace("_", " "),
                                    java.util.Map.of(
                                            "type", "APPOINTMENT_STATUS",
                                            "target", "BookAppointment",
                                            "id", appointment.getAppointmentId()
                                    )
                            )
                    );
        }

        appointment.setStatus(status);
        if (remarks != null && !remarks.isBlank()) {
            appointment.setAdminNotes(remarks);
        }
        repository.save(appointment);

        try {
            emailService.sendEmail(
                    appointment.getEmail(),
                    "Appointment Update — " + appointment.getService(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.statusUpdate(appointment.getFullName(), appointment.getAppointmentId(), status.name())
            );
        } catch (Exception e) {
            log.error("Failed to send appointment-status email: {}", e.getMessage());
        }

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Appointment status updated successfully")
                .data(toResponse(appointment))
                .build();
    }

    @Override
    public ByteArrayInputStream exportAppointments(ExportType exportType) {
        if (exportType == null) {
            throw new RuntimeException("Export type is required (EXCEL, CSV, PDF)");
        }
        java.util.Set<Long> archivedIds = archivedRecordRepository
                .findByLeadType(com.vayurathaEcom.vayuecom.enums.LeadType.APPOINTMENT)
                .stream()
                .map(com.vayurathaEcom.vayuecom.enitity.ArchivedRecord::getEntityId)
                .collect(java.util.stream.Collectors.toSet());
        List<Appointment> data = repository.findAll().stream()
                .filter(a -> !archivedIds.contains(a.getId()))
                .sorted(java.util.Comparator.comparing(Appointment::getId))
                .toList();
        if (data.isEmpty()) {
            throw new RuntimeException("No appointments found to export");
        }
        return fileService.export(
                data,
                exportType,
                "Vayuratha Private Limited",
                "Appointments Report",
                Appointment.class);
    }

    // AppointmentServiceImpl.java-ல:
    @Override
    public ApiResponseDto<?> getMyAppointments(Long userId) {
        List<Appointment> appointments = repository.findByUserId(userId);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Appointments fetched successfully")
                .data(appointments.stream().map(this::toResponse).toList())
                .build();
    }

    private AppointmentResponse toResponse(Appointment a) {
        return AppointmentResponse.builder()
                .id(a.getId())
                .appointmentId(a.getAppointmentId())
                .userId(a.getUserId())
                .fullName(a.getFullName())
                .email(a.getEmail())
                .mobile(a.getMobile())
                .service(a.getService())
                .address(a.getAddress())
                .appointmentDate(a.getAppointmentDate())
                .appointmentTime(a.getAppointmentTime())
                .status(a.getStatus())
                .adminNotes(a.getAdminNotes())
                .createdAt(a.getCreatedAt())
                .updatedAt(a.getUpdatedAt())
                .build();
    }
}
