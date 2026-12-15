package com.vayurathaEcom.vayuecom.DTO.request;
import com.vayurathaEcom.vayuecom.enums
        .EnrollmentStatus;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import lombok.*;

import java.time.LocalDate;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ServiceEnrollmentSearchRequest {
    private String search;

    // Filters
    private List<String> enrollmentIds;
    private List<EnrollmentStatus> statuses;
    private String serviceName;
    private LocalDate fromDate;
    private LocalDate toDate;

    // Pagination
    @Builder.Default
    private Integer page = 0;
    @Builder.Default
    private Integer size = 10;

    @Builder.Default
    private String sortBy = "createdAt";
    @Builder.Default
    private String sortDirection = "DESC";
    private ExportType exportType;

    /** Set by the server for customers: only bookings of this email. Never read from the request body. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String ownerEmail;
}
