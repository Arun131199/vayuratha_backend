package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.StudentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class StudentResponse {
    private Long id;
    private String studentId;
    private String fullName;
    private String email;
    private String mobile;
    private String emergencyContact;
    private String address;
    private String notes;
    private Long courseId;
    private String courseName;
    private String courseImage;
    private Integer progressPercent;
    private String certificateUrl;
    private StudentStatus status;
    private LocalDateTime completedAt;
    private LocalDateTime enrolledAt;
    private LocalDateTime updatedAt;
}