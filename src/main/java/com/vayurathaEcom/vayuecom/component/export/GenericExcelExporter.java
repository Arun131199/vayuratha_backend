package com.vayurathaEcom.vayuecom.component.export;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

@Component
public class GenericExcelExporter {
    private static final short NAVY= IndexedColors.DARK_BLUE.getIndex();
    private static final short WHITE=IndexedColors.WHITE.getIndex();
    private static final short GREY=IndexedColors.GREY_80_PERCENT.getIndex();
    private static final short LIGHT=IndexedColors.GREY_25_PERCENT.getIndex();

    public <T>ByteArrayInputStream export(
            List<T> data,
            String companyName,
            String reportTitle,
            Class<T> clazz
    ){
        List<ColumnMeta> columns = getColumns(clazz);

        try(Workbook wb = new XSSFWorkbook();){
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Sheet sheet = wb.createSheet(reportTitle);

            CellStyle titleStyle  = titleStyle(wb);
            CellStyle metaStyle   = metaStyle(wb);
            CellStyle headerStyle = headerStyle(wb);
            CellStyle dataStyle   = dataStyle(wb);
            CellStyle altStyle    = altDataStyle(wb);

            int rowIdx=0;

            rowIdx=addTitle(sheet, companyName,
                    reportTitle, titleStyle, rowIdx,
                    columns.size());

            rowIdx = addMeta(sheet, metaStyle,
                    rowIdx, data.size());

            addHeaderRow(sheet, headerStyle,
                    rowIdx++, columns);

            boolean alt = false;
            for(T item : data){
                addDataRow(
                        sheet,alt?altStyle:dataStyle,
                        rowIdx++,item,columns,wb
                );
                alt = true;
            }

            for (int i = 0; i < columns.size(); i++) {
                sheet.autoSizeColumn(i);
                int w = sheet.getColumnWidth(i);
                sheet.setColumnWidth(i,
                        Math.min(w + 512, 15000));
            }
            sheet.createFreezePane(0, rowIdx -
                    data.size());

            wb.write(out);
            return new ByteArrayInputStream(
                    out.toByteArray());

        }catch (IOException e){
            throw new RuntimeException(
                    "Excel export failed: " + e.getMessage());
        }
    }
    private int addTitle(Sheet sheet,
                         String company, String title,
                         CellStyle style, int rowIdx, int colCount){
        Row r1=sheet.createRow(rowIdx++);
        r1.setHeightInPoints(22);
        Cell c1=r1.createCell(0);
        c1.setCellValue(company);
        c1.setCellStyle(style);
        sheet.addMergedRegion(new CellRangeAddress(
                rowIdx - 1, rowIdx - 1, 0, colCount - 1));

        Row r2 = sheet.createRow(rowIdx++);
        r2.setHeightInPoints(18);
        Cell c2 = r2.createCell(0);
        c2.setCellValue(title);
        c2.setCellStyle(style);
        sheet.addMergedRegion(new CellRangeAddress(
                rowIdx - 1, rowIdx - 1, 0, colCount - 1));

        return rowIdx;
    }

    private int addMeta(Sheet sheet,
                        CellStyle style, int rowIdx, int total){
        Row r1 = sheet.createRow(rowIdx++);
        r1.createCell(0).setCellValue("Generated On:");
        r1.getCell(0).setCellStyle(style);
        r1.createCell(1).setCellValue(
                LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern(
                                "dd-MM-yyyy HH:mm:ss")));
        r1.getCell(1).setCellStyle(style);

        Row r2 = sheet.createRow(rowIdx++);
        r2.createCell(0).setCellValue("Total Records:");
        r2.getCell(0).setCellStyle(style);
        r2.createCell(1).setCellValue(total);
        r2.getCell(1).setCellStyle(style);

        // Empty row
        sheet.createRow(rowIdx++);

        return rowIdx;
    }

    private void addHeaderRow(Sheet sheet,
                              CellStyle style, int rowIdx,
                              List<ColumnMeta> columns) {

        Row row = sheet.createRow(rowIdx);
        row.setHeightInPoints(22);
        for (int i = 0; i < columns.size(); i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(columns.get(i).header());
            cell.setCellStyle(style);
        }
    }

    private <T> void addDataRow(Sheet sheet,
                                CellStyle style, int rowIdx,
                                T item, List<ColumnMeta> columns,
                                Workbook wb) {

        Row row = sheet.createRow(rowIdx);
        row.setHeightInPoints(18);

        for (int i = 0; i < columns.size(); i++) {
            ColumnMeta col = columns.get(i);
            Cell cell = row.createCell(i);

            try {
                col.field().setAccessible(true);
                Object val = col.field().get(item);

                if (val == null) {
                    cell.setCellValue("-");
                } else if (val instanceof Number n) {
                    cell.setCellValue(n.doubleValue());
                } else if (val instanceof LocalDateTime dt) {
                    cell.setCellValue(dt.format(
                            DateTimeFormatter.ofPattern(
                                    col.dateFormat())));
                } else if (val instanceof Enum<?> e) {
                    // Status color
                    cell.setCellValue(e.name());
                    cell.setCellStyle(
                            statusStyle(wb, e.name()));
                    continue;
                } else {
                    cell.setCellValue(val.toString());
                }
                cell.setCellStyle(style);

            } catch (IllegalAccessException e) {
                cell.setCellValue("-");
                cell.setCellStyle(style);
            }
        }
    }

    private <T> List<ColumnMeta> getColumns(Class<T> clazz) {
        List<ColumnMeta> cols = new ArrayList<>();

        for (Field field : getAllFields(clazz)) {
            ExportColumn ann =
                    field.getAnnotation(ExportColumn.class);
            if (ann != null && !ann.skip()) {
                cols.add(new ColumnMeta(
                        field, ann.header(),
                        ann.order(), ann.dateFormat()));
            }
        }

        cols.sort(Comparator.comparingInt(
                ColumnMeta::order));
        return cols;
    }

    private List<Field> getAllFields(Class<?> clazz) {
        List<Field> fields = new ArrayList<>();
        Class<?> current = clazz;
        while (current != null &&
                current != Object.class) {
            fields.addAll(Arrays.asList(
                    current.getDeclaredFields()));
            current = current.getSuperclass();
        }
        return fields;
    }

    private CellStyle titleStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        s.setAlignment(HorizontalAlignment.CENTER);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        s.setFillForegroundColor(NAVY);
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font f = wb.createFont();
        f.setBold(true);
        f.setFontHeightInPoints((short) 13);
        f.setColor(WHITE);
        s.setFont(f);
        return s;
    }

    private CellStyle metaStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        Font f = wb.createFont();
        f.setBold(true);
        f.setFontHeightInPoints((short) 10);
        s.setFont(f);
        return s;
    }

    private CellStyle headerStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        s.setAlignment(HorizontalAlignment.CENTER);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        s.setFillForegroundColor(GREY);
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        setBorders(s);
        Font f = wb.createFont();
        f.setBold(true);
        f.setColor(WHITE);
        s.setFont(f);
        return s;
    }

    private CellStyle dataStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        s.setAlignment(HorizontalAlignment.CENTER);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        setBorders(s);
        return s;
    }

    private CellStyle altDataStyle(Workbook wb) {
        CellStyle s = dataStyle(wb);
        s.setFillForegroundColor(LIGHT);
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return s;
    }

    private CellStyle statusStyle(Workbook wb, String status) {
        CellStyle s = wb.createCellStyle();
        s.setAlignment(HorizontalAlignment.CENTER);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        setBorders(s);
        Font f = wb.createFont();
        f.setBold(true);

        switch (status) {
            case "PENDING" -> {
                s.setFillForegroundColor(
                        IndexedColors.LIGHT_YELLOW.getIndex());
                f.setColor(IndexedColors.BROWN.getIndex());
            }
            case "ENROLLED" -> {
                s.setFillForegroundColor(
                        IndexedColors.BRIGHT_GREEN.getIndex());
                f.setColor(WHITE);
            }
            case "REJECTED" -> {
                s.setFillForegroundColor(
                        IndexedColors.RED.getIndex());
                f.setColor(WHITE);
            }
            case "UNDER_REVIEW" -> {
                s.setFillForegroundColor(
                        IndexedColors.LIGHT_CORNFLOWER_BLUE
                                .getIndex());
                f.setColor(
                        IndexedColors.DARK_BLUE.getIndex());
            }
            case "PAYMENT_PENDING" -> {
                s.setFillForegroundColor(
                        IndexedColors.LIGHT_ORANGE.getIndex());
                f.setColor(
                        IndexedColors.DARK_RED.getIndex());
            }
            default -> s.setFillForegroundColor(
                    IndexedColors.WHITE.getIndex());
        }

        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        s.setFont(f);
        return s;
    }

    private void setBorders(CellStyle s) {
        s.setBorderTop(BorderStyle.THIN);
        s.setBorderBottom(BorderStyle.THIN);
        s.setBorderLeft(BorderStyle.THIN);
        s.setBorderRight(BorderStyle.THIN);
    }

    // Record class for column metadata
    public record ColumnMeta(
            Field field,
            String header,
            int order,
            String dateFormat) {}

}
