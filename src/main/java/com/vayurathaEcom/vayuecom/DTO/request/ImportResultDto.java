package com.vayurathaEcom.vayuecom.DTO.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportResultDto {
    private int totalRows;
    private int successCount;
    private int failedCount;
    private int skippedCount;
    private List<ImportRowError> errors;

    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Data
    public static class ImportRowError{
        private int rowNumber;
        private String enrollmentId;
        private String email;
        private String reason;
    }
}
