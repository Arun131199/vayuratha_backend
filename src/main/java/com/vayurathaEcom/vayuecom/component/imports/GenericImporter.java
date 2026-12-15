package com.vayurathaEcom.vayuecom.component.imports;

import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class GenericImporter {
    public <T> ImportResult<T> importExcel(MultipartFile file,RowMapper<T> mapper,DuplicateChecker<T> checker) {
        List<T> success = new ArrayList<>();
        List<ImportResult.RowError> errors =
                new ArrayList<>();
        int skipped = 0;

        // WorkbookFactory reads both .xlsx and legacy .xls
        try (Workbook wb = WorkbookFactory.create(
                file.getInputStream())) {

            Sheet sheet = wb.getSheetAt(0);

            for (int i = 1;
                 i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);

                if (row == null || isRowEmpty(row)) {
                    skipped++;
                    continue;
                }

                try {
                    // Parse row → T object
                    T item = mapper.mapExcelRow(
                            row, i + 1);

                    // Duplicate check
                    String dup = checker.check(
                            item, success);
                    if (dup != null) {
                        errors.add(new ImportResult
                                .RowError(i + 1, null, dup));
                        continue;
                    }

                    success.add(item);

                } catch (Exception e) {
                    errors.add(new ImportResult
                            .RowError(i + 1, null,
                            e.getMessage()));
                }
            }

        } catch (IOException e) {
            throw new RuntimeException("We could not read this Excel file. Please check it and try again", e);
        }
        return ImportResult.<T>builder()
                .totalRows(success.size() + errors.size())
                .successItems(success)
                .errors(errors)
                .skippedCount(skipped)
                .build();
    }

    public <T> ImportResult<T> importCsv(MultipartFile file,RowMapper<T> mapper,DuplicateChecker<T> checker) {

        List<T> success = new ArrayList<>();
        List<ImportResult.RowError> errors = new ArrayList<>();
        int skipped = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            String line;
            int lineNum = 0;
            boolean headerSkipped = false;

            while ((line = reader.readLine()) != null) {
                lineNum++;
                int rowNum = lineNum;

                // a quoted cell may contain line breaks: keep reading until quotes balance
                while (countQuotes(line) % 2 != 0) {
                    String next = reader.readLine();
                    if (next == null) break;
                    lineNum++;
                    line = line + "\n" + next;
                }

                if (!headerSkipped) {
                    // BOM + header skip
                    headerSkipped = true;
                    continue;
                }
                if (line.isBlank()) {
                    skipped++;
                    continue;
                }

                try {
                    String[] cols = parseCsvLine(line);
                    T item = mapper.mapCsvRow(cols, rowNum);

                    String dup = checker.check(item, success);
                    if (dup != null) {
                        errors.add(new ImportResult.RowError(rowNum, null, dup));
                        continue;
                    }

                    success.add(item);

                } catch (Exception e) {
                    errors.add(new ImportResult.RowError(rowNum, null, com.vayurathaEcom.vayuecom.exception.FriendlyMessage.of(e, com.vayurathaEcom.vayuecom.exception.FriendlyMessage.BAD_ROW)));
                }
            }

        } catch (IOException e) {
            throw new RuntimeException("We could not read this CSV file. Please check it and try again", e);
        }

        return ImportResult.<T>builder()
                .totalRows(success.size() + errors.size())
                .successItems(success)
                .errors(errors)
                .skippedCount(skipped)
                .build();
    }

    private int countQuotes(String line) {
        int n = 0;
        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) == '"') n++;
        }
        return n;
    }

    private String[] parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder curr = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    curr.append('"'); // escaped quote ""
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                result.add(curr.toString().trim());
                curr = new StringBuilder();
            } else {
                curr.append(c);
            }
        }
        result.add(curr.toString().trim());
        return result.toArray(new String[0]);
    }

    /**
     * Reads any Excel cell as text: whole numbers without ".0",
     * date cells as yyyy-MM-dd, formulas by their cached value.
     */
    public static String cellToString(Cell cell) {
        if (cell == null) return "";
        CellType type = cell.getCellType() == CellType.FORMULA
                ? cell.getCachedFormulaResultType()
                : cell.getCellType();
        return switch (type) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getLocalDateTimeCellValue().toLocalDate().toString();
                }
                double v = cell.getNumericCellValue();
                yield v == Math.floor(v) && !Double.isInfinite(v)
                        ? String.valueOf((long) v)
                        : java.math.BigDecimal.valueOf(v).toPlainString();
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }

    private boolean isRowEmpty(Row row) {
        for (Cell cell : row) {
            if (cell != null &&
                    cell.getCellType() != CellType.BLANK)
                return false;
        }
        return true;
    }

    @FunctionalInterface
    public interface RowMapper<T> {
        T mapExcelRow(Row row, int rowNum)
                throws Exception;
        default T mapCsvRow(String[] cols, int rowNum)
                throws Exception { return null; }
    }

    @FunctionalInterface
    public interface DuplicateChecker<T> {
        String check(T item, List<T> existing);
    }

}
