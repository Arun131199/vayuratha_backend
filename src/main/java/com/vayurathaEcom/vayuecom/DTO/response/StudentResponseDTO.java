package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class StudentResponseDTO {

    private Long id;

    private String enrollmentId;

    private Long userId;

    private String fullName;

    private String email;

    private String mobile;

    private String course;

    private Integer progressPercent;

    private String status;

    private LocalDate enrollmentDate;

    private String emergencyContact;

    private String address;

    private String note;
}