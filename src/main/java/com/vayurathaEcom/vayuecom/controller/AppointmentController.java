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

    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> create(@Valid @RequestBody AppointmentRequest request) {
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
        AppointmentStatus status = AppointmentStatus.valueOf(body.get("status"));
        String remarks = body.get("remarks");
        return ResponseEntity.ok(appointmentService.updateStatus(id, status, remarks));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam ExportType exportType) throws Exception {
        var data = appointmentService.exportAppointments(exportType);
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=appointments." + exportType.name().toLowerCase());
        return ResponseEntity.ok().headers(headers).body(data.readAllBytes());
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getMyAppointments(@PathVariable Long userId) {
        return ResponseEntity.ok(appointmentService.getMyAppointments(userId));
    }
}