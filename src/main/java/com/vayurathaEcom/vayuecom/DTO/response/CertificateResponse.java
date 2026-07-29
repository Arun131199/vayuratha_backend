package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CertificateResponse {
    private String enrollmentId;
    private String studentName;
    private String courseName;
    private String courseCode;
    private String certificateUrl;
    private LocalDateTime completedAt;
    private LocalDateTime issuedAt;
}
