package com.vayurathaEcom.vayuecom.component.export;

import org.springframework.stereotype.Component;

import java.io.*;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class GenericCsvExporter {
    public <T>ByteArrayInputStream export(
            List<T> data,
            String companyName,
            String reportTitle,
            Class<T> claszz
    ){
        List<GenericExcelExporter.ColumnMeta> columns=getColumns(claszz);
        try {
            ByteArrayOutputStream out =
                    new ByteArrayOutputStream();


            out.write(new byte[]{
                    (byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

            PrintWriter writer = new PrintWriter(
                    new OutputStreamWriter(out,
                            StandardCharsets.UTF_8));

            // Meta
            writer.println(companyName);
            writer.println(reportTitle);
            writer.println("Generated On," +
                    LocalDateTime.now().format(
                            DateTimeFormatter.ofPattern(
                                    "dd-MM-yyyy HH:mm:ss")));
            writer.println("Total Records," + data.size());
            writer.println();

            // Headers
            writer.println(columns.stream()
                    .map(GenericExcelExporter.ColumnMeta::header)
                    .map(this::escape)
                    .reduce((a, b) -> a + "," + b)
                    .orElse(""));

            // Data rows
            for (T item : data) {
                List<String> row = new ArrayList<>();
                for (var col : columns) {
                    try {
                        col.field().setAccessible(true);
                        Object val = col.field().get(item);
                        row.add(escape(formatValue(
                                val, col.dateFormat())));
                    } catch (IllegalAccessException e) {
                        row.add("");
                    }
                }
                writer.println(String.join(",", row));
            }

            writer.flush();
            return new ByteArrayInputStream(
                    out.toByteArray());

        } catch (IOException e) {
            throw new RuntimeException(
                    "CSV export failed: " + e.getMessage());
        }
    }

    private String formatValue(Object val, String fmt) {
        if (val == null) return "";
        if (val instanceof LocalDateTime dt) {
            return dt.format(
                    DateTimeFormatter.ofPattern(fmt));
        }
        if (val instanceof Enum<?> e) return e.name();
        return val.toString();
    }

    private String escape(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") ||
                val.contains("\n")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }

    private <T> List<GenericExcelExporter.ColumnMeta>
    getColumns(Class<T> clazz) {
        List<GenericExcelExporter.ColumnMeta> cols =
                new ArrayList<>();
        for (Field f : clazz.getDeclaredFields()) {
            ExportColumn ann =
                    f.getAnnotation(ExportColumn.class);
            if (ann != null && !ann.skip()) {
                cols.add(new GenericExcelExporter
                        .ColumnMeta(f, ann.header(),
                        ann.order(), ann.dateFormat()));
            }
        }
        cols.sort(Comparator.comparingInt(
                GenericExcelExporter.ColumnMeta::order));
        return cols;
    }
}
