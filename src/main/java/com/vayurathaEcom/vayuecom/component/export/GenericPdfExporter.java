package com.vayurathaEcom.vayuecom.component.export;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

@Component
public class GenericPdfExporter {
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    // ── Brand Colors ──
    private static final BaseColor NAVY =
            new BaseColor(10, 22, 40);
    private static final BaseColor CYAN =
            new BaseColor(6, 182, 212);
    private static final BaseColor LIGHT_GRAY =
            new BaseColor(240, 244, 248);
    private static final BaseColor WHITE =
            BaseColor.WHITE;
    private static final BaseColor TEXT_DARK =
            new BaseColor(30, 30, 30);

    // ── Status Colors ──
    private static final BaseColor PENDING_BG =
            new BaseColor(254, 243, 199);
    private static final BaseColor REVIEW_BG =
            new BaseColor(219, 234, 254);
    private static final BaseColor PAYMENT_BG =
            new BaseColor(255, 237, 213);
    private static final BaseColor ENROLLED_BG =
            new BaseColor(209, 250, 229);
    private static final BaseColor REJECTED_BG =
            new BaseColor(254, 226, 226);

    public <T> ByteArrayInputStream export(
            List<T> data,
            String companyName,
            String reportTitle,
            Class<T> clazz) {

        // Annotation-ல் இருந்து columns எடு
        List<ColumnMeta> columns = getColumns(clazz);

        try {
            ByteArrayOutputStream out =
                    new ByteArrayOutputStream();

            // A4 Landscape
            Document document = new Document(
                    PageSize.A4.rotate(), 20, 20, 30, 30);

            PdfWriter writer =
                    PdfWriter.getInstance(document, out);

            // Footer every page
            writer.setPageEvent(
                    new PdfPageEventHelper() {
                        @Override
                        public void onEndPage(
                                PdfWriter w, Document doc) {
                            addFooter(w, doc);
                        }
                    });

            document.open();

            // 1. Header banner
            addHeader(document, companyName,
                    reportTitle, data.size());

            // 2. Data table
            addTable(document, data, columns);

            document.close();

            return new ByteArrayInputStream(
                    out.toByteArray());

        } catch (Exception e) {
            throw new RuntimeException(
                    "PDF export failed: " + e.getMessage());
        }
    }

    // ── Header Banner ──
    private void addHeader(
            Document doc,
            String companyName,
            String reportTitle,
            int totalRecords) throws DocumentException {

        // Navy banner
        PdfPTable banner = new PdfPTable(1);
        banner.setWidthPercentage(100);

        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(NAVY);
        cell.setPadding(14);
        cell.setBorder(Rectangle.NO_BORDER);

        Font compFont = new Font(
                Font.FontFamily.HELVETICA, 16,
                Font.BOLD, WHITE);
        Paragraph comp = new Paragraph(
                companyName, compFont);
        comp.setAlignment(Element.ALIGN_CENTER);

        Font titleFont = new Font(
                Font.FontFamily.HELVETICA, 11,
                Font.NORMAL, CYAN);
        Paragraph title = new Paragraph(
                reportTitle, titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingBefore(4);

        cell.addElement(comp);
        cell.addElement(title);
        banner.addCell(cell);
        doc.add(banner);

        // Meta row
        PdfPTable meta = new PdfPTable(3);
        meta.setWidthPercentage(100);
        meta.setSpacingBefore(6);
        meta.setSpacingAfter(10);
        meta.setWidths(new float[]{2f, 2f, 1f});

        Font boldFont = new Font(
                Font.FontFamily.HELVETICA, 8,
                Font.BOLD, TEXT_DARK);
        Font normalFont = new Font(
                Font.FontFamily.HELVETICA, 8,
                Font.NORMAL, TEXT_DARK);

        addMetaCell(meta, "Generated On: ",
                LocalDateTime.now().format(FORMATTER),
                boldFont, normalFont);
        addMetaCell(meta, "Report: ",
                reportTitle, boldFont, normalFont);
        addMetaCell(meta, "Total Records: ",
                String.valueOf(totalRecords),
                boldFont, normalFont);

        doc.add(meta);
    }

    private void addMetaCell(
            PdfPTable table,
            String label,
            String value,
            Font labelFont,
            Font valueFont) {

        Phrase phrase = new Phrase();
        phrase.add(new Chunk(label, labelFont));
        phrase.add(new Chunk(value, valueFont));

        PdfPCell cell = new PdfPCell(phrase);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setBackgroundColor(LIGHT_GRAY);
        cell.setPadding(6);
        table.addCell(cell);
    }

    // ── Data Table ──
    private <T> void addTable(
            Document doc,
            List<T> data,
            List<ColumnMeta> columns)
            throws DocumentException {

        // +1 for serial number
        PdfPTable table =
                new PdfPTable(columns.size() + 1);
        table.setWidthPercentage(100);

        // Build widths
        float[] widths = new float[columns.size() + 1];
        widths[0] = 0.8f; // # column
        for (int i = 1; i <= columns.size(); i++) {
            widths[i] = 2f;
        }
        table.setWidths(widths);

        Font headerFont = new Font(
                Font.FontFamily.HELVETICA, 8,
                Font.BOLD, WHITE);

        // # Header
        addHeaderCell(table, "#", headerFont);

        // Column headers
        for (ColumnMeta col : columns) {
            addHeaderCell(table, col.header(), headerFont);
        }

        // Data rows
        Font dataFont = new Font(
                Font.FontFamily.HELVETICA, 7.5f,
                Font.NORMAL, TEXT_DARK);

        boolean alt = false;
        int index = 1;

        for (T item : data) {
            BaseColor rowBg = alt ? LIGHT_GRAY : WHITE;
            alt = !alt;

            // Serial number
            addDataCell(table,
                    String.valueOf(index++),
                    dataFont, rowBg,
                    Element.ALIGN_CENTER);

            // Data cells
            for (ColumnMeta col : columns) {
                try {
                    col.field().setAccessible(true);
                    Object val = col.field().get(item);

                    if (val instanceof Enum<?> e) {
                        addStatusCell(table, e.name());
                    } else {
                        addDataCell(table,
                                formatValue(val,
                                        col.dateFormat()),
                                dataFont, rowBg,
                                Element.ALIGN_LEFT);
                    }
                } catch (IllegalAccessException e) {
                    addDataCell(table, "-",
                            dataFont, rowBg,
                            Element.ALIGN_CENTER);
                }
            }
        }

        // Empty state
        if (data.isEmpty()) {
            PdfPCell empty = new PdfPCell(
                    new Phrase("No records found",
                            new Font(
                                    Font.FontFamily.HELVETICA,
                                    10, Font.ITALIC,
                                    TEXT_DARK)));
            empty.setColspan(columns.size() + 1);
            empty.setHorizontalAlignment(
                    Element.ALIGN_CENTER);
            empty.setPadding(20);
            table.addCell(empty);
        }

        doc.add(table);
    }

    private void addHeaderCell(
            PdfPTable table,
            String text,
            Font font) {

        PdfPCell cell = new PdfPCell(
                new Phrase(text, font));
        cell.setBackgroundColor(NAVY);
        cell.setHorizontalAlignment(
                Element.ALIGN_CENTER);
        cell.setVerticalAlignment(
                Element.ALIGN_MIDDLE);
        cell.setPadding(6);
        cell.setBorderColor(CYAN);
        table.addCell(cell);
    }

    private void addDataCell(
            PdfPTable table,
            String value,
            Font font,
            BaseColor bg,
            int alignment) {

        PdfPCell cell = new PdfPCell(
                new Phrase(value != null
                        ? value : "-", font));
        cell.setBackgroundColor(bg);
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(
                Element.ALIGN_MIDDLE);
        cell.setPadding(5);
        cell.setBorderColor(
                new BaseColor(220, 220, 220));
        table.addCell(cell);
    }

    private void addStatusCell(
            PdfPTable table,
            String status) {

        BaseColor bg = switch (status) {
            case "PENDING"         -> PENDING_BG;
            case "UNDER_REVIEW"    -> REVIEW_BG;
            case "PAYMENT_PENDING" -> PAYMENT_BG;
            case "ENROLLED"        -> ENROLLED_BG;
            case "REJECTED"        -> REJECTED_BG;
            default                -> WHITE;
        };

        BaseColor textColor = switch (status) {
            case "ENROLLED" ->
                    new BaseColor(6, 95, 70);
            case "REJECTED" ->
                    new BaseColor(153, 27, 27);
            case "PENDING"  ->
                    new BaseColor(146, 64, 14);
            default         -> TEXT_DARK;
        };

        Font font = new Font(
                Font.FontFamily.HELVETICA, 7,
                Font.BOLD, textColor);

        PdfPCell cell = new PdfPCell(
                new Phrase(status, font));
        cell.setBackgroundColor(bg);
        cell.setHorizontalAlignment(
                Element.ALIGN_CENTER);
        cell.setVerticalAlignment(
                Element.ALIGN_MIDDLE);
        cell.setPadding(5);
        cell.setBorderColor(
                new BaseColor(220, 220, 220));
        table.addCell(cell);
    }

    // ── Page Footer ──
    private void addFooter(
            PdfWriter writer,
            Document doc) {

        PdfContentByte cb = writer.getDirectContent();
        Font font = new Font(
                Font.FontFamily.HELVETICA, 7,
                Font.NORMAL,
                new BaseColor(120, 120, 120));

        ColumnText.showTextAligned(cb,
                Element.ALIGN_LEFT,
                new Phrase("© Vayuratha Private Limited",
                        font),
                doc.left(), doc.bottom() - 10, 0);

        ColumnText.showTextAligned(cb,
                Element.ALIGN_CENTER,
                new Phrase("Generated: " +
                        LocalDateTime.now()
                                .format(FORMATTER), font),
                (doc.left() + doc.right()) / 2,
                doc.bottom() - 10, 0);

        ColumnText.showTextAligned(cb,
                Element.ALIGN_RIGHT,
                new Phrase("Page " +
                        writer.getPageNumber(), font),
                doc.right(), doc.bottom() - 10, 0);
    }

    // ── Helpers ──
    private String formatValue(Object val, String fmt) {
        if (val == null) return "-";
        if (val instanceof LocalDateTime dt) {
            return dt.format(
                    DateTimeFormatter.ofPattern(fmt));
        }
        if (val instanceof Enum<?> e) return e.name();
        return val.toString();
    }

    private <T> List<ColumnMeta> getColumns(
            Class<T> clazz) {

        List<ColumnMeta> cols = new ArrayList<>();

        List<Field> fields = getAllFields(clazz);
        for (Field field : fields) {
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

    public record ColumnMeta(
            Field field,
            String header,
            int order,
            String dateFormat) {
    }
}
