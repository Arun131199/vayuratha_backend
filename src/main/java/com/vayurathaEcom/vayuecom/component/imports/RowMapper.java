package com.vayurathaEcom.vayuecom.component.imports;

import org.apache.poi.ss.usermodel.Row;

public interface RowMapper<T> {
    T mapExcelRow(Row row, int rowNum) throws Exception;
    default T mapCsvRow(String[] cols, int rowNum)
            throws Exception {
        return null;
    }

}
