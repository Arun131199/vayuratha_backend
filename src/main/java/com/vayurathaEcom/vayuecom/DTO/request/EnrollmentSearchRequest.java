package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EnrollmentSearchRequest {
    private String search;

    private List<EnrollmentStatus> statuses;

    private List<String> enrollmentId;
    private String gender;

    private String city;

    private String state;

    private String country;

    private Integer minAge;

    private Integer maxAge;

    private LocalDate fromDate;

    private LocalDate toDate;

    @Builder.Default
    private Integer page = 0;
    @Builder.Default
    private Integer size = 10;

    // Sorting
    @Builder.Default
    private String sortBy = "createdAt";
    @Builder.Default
    private String sortDirection = "DESC";
    private ExportType exportType;

}
