package com.vayurathaEcom.vayuecom.component;

import com.vayurathaEcom.vayuecom.component.export.GenericCsvExporter;
import com.vayurathaEcom.vayuecom.component.export.GenericExcelExporter;
import com.vayurathaEcom.vayuecom.component.export.GenericPdfExporter;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class FileExportImportService {
    private final GenericExcelExporter excelExporter;
    private final GenericCsvExporter csvExporter;
    private final GenericPdfExporter pdfExporter;
    private final GenericImporter importer;

    public <T> ByteArrayInputStream export(
            List<T> data,
            ExportType type,
            String companyName,
            String reportTitle,
            Class<T> clazz) {

        if (data == null || data.isEmpty()) {
            throw new RuntimeException(
                    "No data found to export");
        }

        log.info("Exporting {} records as {}",
                data.size(), type);

        return switch (type) {
            case EXCEL -> excelExporter.export(
                    data, companyName,
                    reportTitle, clazz);

            case CSV -> csvExporter.export(
                    data, companyName,
                    reportTitle, clazz);

            case PDF -> pdfExporter.export(
                    data, companyName,
                    reportTitle, clazz);
        };
    }

    public <T> ImportResult<T> importFile(
            MultipartFile file,
            GenericImporter.RowMapper<T> mapper,
            GenericImporter.DuplicateChecker<T> checker) {

        validateFile(file);

        String filename =
                file.getOriginalFilename();

        log.info("Importing file: {}", filename);

        String lower = filename != null ? filename.toLowerCase(java.util.Locale.ROOT) : "";
        boolean isExcel = lower.endsWith(".xlsx") || lower.endsWith(".xls");

        return isExcel
                ? importer.importExcel(
                file, mapper, checker)
                : importer.importCsv(
                file, mapper, checker);
    }

    public String getContentType(ExportType type) {
        return switch (type) {
            case EXCEL ->
                    "application/vnd.openxmlformats-" +
                            "officedocument.spreadsheetml.sheet";
            case PDF ->
                    "application/pdf";
            case CSV ->
                    "text/csv";
        };
    }

    public String getFilename(
            ExportType type,
            String baseName) {
        String ext = switch (type) {
            case EXCEL -> ".xlsx";
            case PDF   -> ".pdf";
            case CSV   -> ".csv";
        };
        return baseName + ext;
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new RuntimeException(
                    "File is empty");
        }

        String filename =
                file.getOriginalFilename();

        String lower = filename != null ? filename.toLowerCase(java.util.Locale.ROOT) : null;
        if (lower == null ||
                (!lower.endsWith(".xlsx") &&
                        !lower.endsWith(".xls") &&
                        !lower.endsWith(".csv"))) {
            throw new RuntimeException(
                    "Only .xlsx, .xls, .csv allowed");
        }

        // Max 10MB
        long maxSize = 10L * 1024 * 1024;
        if (file.getSize() > maxSize) {
            throw new RuntimeException(
                    "File size exceeds 10MB limit");
        }
    }

}
