package com.vayurathaEcom.vayuecom.component;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;

@Component
public class CertificateGenerator {

    public byte[] generate(String studentName, String courseName, String certificateId, LocalDateTime completedAt) {
        try {
            Document document = new Document(PageSize.A4.rotate(), 50, 50, 50, 50);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = new Font(Font.FontFamily.TIMES_ROMAN, 32, Font.BOLD, new BaseColor(30, 30, 30));
            Font subTitleFont = new Font(Font.FontFamily.HELVETICA, 14, Font.NORMAL, new BaseColor(90, 90, 90));
            Font nameFont = new Font(Font.FontFamily.TIMES_ROMAN, 28, Font.BOLDITALIC, new BaseColor(184, 134, 11));
            Font bodyFont = new Font(Font.FontFamily.HELVETICA, 14, Font.NORMAL, new BaseColor(60, 60, 60));
            Font courseFont = new Font(Font.FontFamily.HELVETICA, 18, Font.BOLD, new BaseColor(30, 30, 30));
            Font footerFont = new Font(Font.FontFamily.HELVETICA, 10, Font.ITALIC, new BaseColor(120, 120, 120));

            Paragraph company = new Paragraph("VAYURATHA PRIVATE LIMITED", subTitleFont);
            company.setAlignment(Element.ALIGN_CENTER);
            document.add(company);

            document.add(Chunk.NEWLINE);

            Paragraph title = new Paragraph("Certificate of Completion", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);

            document.add(Chunk.NEWLINE);
            document.add(Chunk.NEWLINE);

            Paragraph presented = new Paragraph("This certificate is proudly presented to", bodyFont);
            presented.setAlignment(Element.ALIGN_CENTER);
            document.add(presented);

            document.add(Chunk.NEWLINE);

            Paragraph name = new Paragraph(studentName, nameFont);
            name.setAlignment(Element.ALIGN_CENTER);
            document.add(name);

            document.add(Chunk.NEWLINE);

            Paragraph forCourse = new Paragraph("for successfully completing the course", bodyFont);
            forCourse.setAlignment(Element.ALIGN_CENTER);
            document.add(forCourse);

            document.add(Chunk.NEWLINE);

            Paragraph course = new Paragraph(courseName, courseFont);
            course.setAlignment(Element.ALIGN_CENTER);
            document.add(course);

            document.add(Chunk.NEWLINE);
            document.add(Chunk.NEWLINE);
            document.add(Chunk.NEWLINE);

            String dateStr = completedAt.format(DateTimeFormatter.ofPattern("dd MMMM yyyy"));
            Paragraph date = new Paragraph("Date of Completion: " + dateStr, bodyFont);
            date.setAlignment(Element.ALIGN_CENTER);
            document.add(date);

            document.add(Chunk.NEWLINE);

            Paragraph certId = new Paragraph("Certificate ID: " + certificateId, footerFont);
            certId.setAlignment(Element.ALIGN_CENTER);
            document.add(certId);

            document.close();
            return out.toByteArray();

        } catch (DocumentException e) {
            throw new RuntimeException("The certificate could not be created. Please try again", e);
        }
    }
}