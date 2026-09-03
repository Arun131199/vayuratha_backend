package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.ExportType;
import com.vayurathaEcom.vayuecom.enums.ProjectCategory;
import com.vayurathaEcom.vayuecom.enums.ProjectStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProjectSearchRequest {
    private String search;
    private ProjectStatus status;
    private ProjectCategory category;
    private LocalDate dateFrom;
    private LocalDate dateTo;
    private List<String> projectCodes;
    private ExportType exportType;
    private Integer page;
    private Integer size;
}