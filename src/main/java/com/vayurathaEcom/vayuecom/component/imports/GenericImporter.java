package com.vayurathaEcom.vayuecom.component.imports;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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

        try (Workbook wb = new XSSFWorkbook(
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
            throw new RuntimeException(
                    "Excel read failed: " + e.getMessage());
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
        List<ImportResult.RowError> errors =
                new ArrayList<>();
        int skipped = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                        file.getInputStream(),
                        StandardCharsets.UTF_8))) {

            String line;
            int lineNum = 0;

            while ((line = reader.readLine()) != null) {
                lineNum++;
                if (lineNum == 1) {
                    // BOM + header skip
                    line = line.replace("\uFEFF", "");
                    continue;
                }
                if (line.isBlank()) {
                    skipped++;
                    continue;
                }

                try {
                    String[] cols = parseCsvLine(line);
                    T item = mapper.mapCsvRow(
                            cols, lineNum);

                    String dup = checker.check(
                            item, success);
                    if (dup != null) {
                        errors.add(new ImportResult
                                .RowError(lineNum, null, dup));
                        continue;
                    }

                    success.add(item);

                } catch (Exception e) {
                    errors.add(new ImportResult
                            .RowError(lineNum, null,
                            e.getMessage()));
                }
            }

        } catch (IOException e) {
            throw new RuntimeException(
                    "CSV read failed: " + e.getMessage());
        }

        return ImportResult.<T>builder()
                .totalRows(success.size() + errors.size())
                .successItems(success)
                .errors(errors)
                .skippedCount(skipped)
                .build();
    }

    private String[] parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder curr = new StringBuilder();
        for (char c : line.toCharArray()) {
            if (c == '"') inQuotes = !inQuotes;
            else if (c == ',' && !inQuotes) {
                result.add(curr.toString().trim());
                curr = new StringBuilder();
            } else curr.append(c);
        }
        result.add(curr.toString().trim());
        return result.toArray(new String[0]);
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
