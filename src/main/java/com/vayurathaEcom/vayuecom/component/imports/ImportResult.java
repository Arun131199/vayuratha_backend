package com.vayurathaEcom.vayuecom.component.imports;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor

public class ImportResult<T> {
    private int totalRows;
    private int skippedCount;
    private List<T> successItems;
    private List<RowError> errors;

    public int getSuccessCount() {
        return successItems != null
                ? successItems.size() : 0;
    }
    public int getFailedCount() {
        return errors != null ? errors.size() : 0;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RowError {
        private int rowNumber;
        private String identifier;
        private String reason;
    }
}
