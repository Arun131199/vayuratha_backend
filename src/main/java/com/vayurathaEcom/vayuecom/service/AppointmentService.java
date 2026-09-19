package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.AppointmentRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enums.AppointmentStatus;
import com.vayurathaEcom.vayuecom.enums.ExportType;

import java.io.ByteArrayInputStream;

public interface AppointmentService {
    ApiResponseDto<?> createAppointment(AppointmentRequest request);
    ApiResponseDto<?> getAllAppointments();
    ApiResponseDto<?> getAppointmentById(Long id);
    ApiResponseDto<?> updateStatus(Long id, AppointmentStatus status, String remarks);
    ByteArrayInputStream exportAppointments(ExportType exportType);
    ApiResponseDto<?> getMyAppointments(Long userId);
}