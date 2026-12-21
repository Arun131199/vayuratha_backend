package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.AppointmentRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.AppointmentStatus;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import com.vayurathaEcom.vayuecom.service.AppointmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final com.vayurathaEcom.vayuecom.security.AccessGuard accessGuard;

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> create(@Valid @RequestBody AppointmentRequest request) {
        // guests may book too; an account is linked only when it is the caller's own
        if (!accessGuard.isStaff()) request.setUserId(accessGuard.mobileUserId());
        ApiResponseDto<?> response = appointmentService.createAppointment(request);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll() {
        return ResponseEntity.ok(appointmentService.getAllAppointments());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getById(@PathVariable Long id) {
        ApiResponseDto<?> response = appointmentService.getAppointmentById(id);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponseDto<?>> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        AppointmentStatus status = com.vayurathaEcom.vayuecom.util.EnumParams.require(AppointmentStatus.class, body.get("status"), "status");
        String remarks = body.get("remarks");
        return ResponseEntity.ok(appointmentService.updateStatus(id, status, remarks));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam ExportType exportType) throws Exception {
        var data = appointmentService.exportAppointments(exportType);
        String extension = switch (exportType) {
            case EXCEL -> "xlsx";
            case PDF -> "pdf";
            case CSV -> "csv";
        };
        String contentType = switch (exportType) {
            case EXCEL -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case PDF -> "application/pdf";
            case CSV -> "text/csv";
        };
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=appointments." + extension);
        headers.add(HttpHeaders.CONTENT_TYPE, contentType);
        return ResponseEntity.ok().headers(headers).body(data.readAllBytes());
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getMyAppointments(@PathVariable Long userId) {
        return ResponseEntity.ok(appointmentService.getMyAppointments(userId));
    }
}