package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ExportRequest {
    @JsonProperty("export_type")
    private ExportType exportType;

    private List<String> enrollmentIds;
    private String search;

    private List<EnrollmentStatus> statuses;
    private String gender;
    private String city;
    private String state;
    private String country;
    private Integer minAge;
    private Integer maxAge;
    private LocalDate fromDate;
    private LocalDate toDate;
}
