package com.vayurathaEcom.vayuecom.serviceImpl;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import com.vayurathaEcom.vayuecom.service.CertificateGeneratorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class CertificateGeneratorServiceImpl implements CertificateGeneratorService {

    private final CloudinaryServiceImpl cloudinary;

    private static final BaseColor GOLD = new BaseColor(234, 179, 8);
    private static final BaseColor DARK = new BaseColor(31, 41, 55);
    private static final BaseColor GRAY = new BaseColor(107, 114, 128);

    @Override
    public String generateAndUploadCertificate(String studentName, String courseName, String enrollmentId, String completionDate) {
        try {
            byte[] pdfBytes = buildCertificatePdf(studentName, courseName, enrollmentId, completionDate);
            String url = cloudinary.uploadBytes(pdfBytes, "certificates", enrollmentId + ".pdf");
            log.info("Certificate generated and uploaded: {}", url);
            return url;
        } catch (Exception e) {
            log.error("Failed to generate certificate: {}", e.getMessage());
            return null;
        }
    }

    private byte[] buildCertificatePdf(String studentName, String courseName, String enrollmentId, String completionDate) throws DocumentException, IOException {
        Document document = new Document(PageSize.A4.rotate(), 40, 40, 40, 40);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfWriter writer = PdfWriter.getInstance(document, out);
        document.open();

        PdfContentByte canvas = writer.getDirectContentUnder();
        Rectangle pageRect = document.getPageSize();

        // Outer + inner border
        canvas.setColorStroke(GOLD);
        canvas.setLineWidth(4);
        canvas.rectangle(25, 25, pageRect.getWidth() - 50, pageRect.getHeight() - 50);
        canvas.stroke();

        canvas.setColorStroke(DARK);
        canvas.setLineWidth(1);
        canvas.rectangle(35, 35, pageRect.getWidth() - 70, pageRect.getHeight() - 70);
        canvas.stroke();

        Font companyFont = new Font(Font.FontFamily.HELVETICA, 16, Font.BOLD, DARK);
        Font titleFont = new Font(Font.FontFamily.TIMES_ROMAN, 34, Font.BOLD, DARK);
        Font subtitleFont = new Font(Font.FontFamily.HELVETICA, 13, Font.NORMAL, GRAY);
        Font nameFont = new Font(Font.FontFamily.TIMES_ROMAN, 28, Font.BOLDITALIC, GOLD);
        Font bodyFont = new Font(Font.FontFamily.HELVETICA, 14, Font.NORMAL, DARK);
        Font courseFont = new Font(Font.FontFamily.HELVETICA, 18, Font.BOLD, DARK);
        Font footerFont = new Font(Font.FontFamily.HELVETICA, 10, Font.NORMAL, GRAY);
        Font signLabelFont = new Font(Font.FontFamily.HELVETICA, 11, Font.BOLD, DARK);
        Font signSubFont = new Font(Font.FontFamily.HELVETICA, 9, Font.NORMAL, GRAY);

        // Logo (top center)
        try {
            Image logo = loadClasspathImage("certificate-assets/logo.png");
            logo.scaleToFit(90, 90);
            logo.setAlignment(Element.ALIGN_CENTER);
            document.add(logo);
        } catch (Exception ex) {
            log.warn("Certificate logo not found, skipping: {}", ex.getMessage());
        }

        Paragraph company = new Paragraph("VAYURATHA PRIVATE LIMITED", companyFont);
        company.setAlignment(Element.ALIGN_CENTER);
        company.setSpacingBefore(10f);
        document.add(company);

        Paragraph title = new Paragraph("Certificate of Completion", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingBefore(20f);
        document.add(title);

        Paragraph subtitle = new Paragraph("This certificate is proudly presented to", subtitleFont);
        subtitle.setAlignment(Element.ALIGN_CENTER);
        subtitle.setSpacingBefore(18f);
        document.add(subtitle);

        Paragraph name = new Paragraph(studentName, nameFont);
        name.setAlignment(Element.ALIGN_CENTER);
        name.setSpacingBefore(12f);
        document.add(name);

        Paragraph body = new Paragraph("for successfully completing the course", bodyFont);
        body.setAlignment(Element.ALIGN_CENTER);
        body.setSpacingBefore(12f);
        document.add(body);

        Paragraph course = new Paragraph(courseName, courseFont);
        course.setAlignment(Element.ALIGN_CENTER);
        course.setSpacingBefore(8f);
        document.add(course);

        Paragraph date = new Paragraph("Completed on: " + completionDate, bodyFont);
        date.setAlignment(Element.ALIGN_CENTER);
        date.setSpacingBefore(18f);
        document.add(date);

        // Signature block (bottom right) — drawn directly at fixed position
        try {
            Image signature = loadClasspathImage("certificate-assets/signature.png");
            signature.scaleToFit(120, 50);
            float sigX = pageRect.getWidth() - 220;
            float sigY = 110;
            signature.setAbsolutePosition(sigX, sigY);
            document.add(signature);

            // Line above label
            canvas.setColorStroke(GRAY);
            canvas.setLineWidth(0.7f);
            canvas.moveTo(sigX, sigY - 5);
            canvas.lineTo(sigX + 140, sigY - 5);
            canvas.stroke();

            ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                    new Phrase("Founder & CEO", signLabelFont), sigX, sigY - 20, 0);
            ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                    new Phrase("Vayuratha Private Limited", signSubFont), sigX, sigY - 34, 0);
        } catch (Exception ex) {
            log.warn("Certificate signature not found, skipping: {}", ex.getMessage());
        }

        // Certificate ID (bottom left)
        ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                new Phrase("Certificate ID: " + enrollmentId, footerFont), 60, 100, 0);

        document.close();
        return out.toByteArray();
    }

    private Image loadClasspathImage(String path) throws IOException, BadElementException {
        ClassPathResource resource = new ClassPathResource(path);
        try (InputStream is = resource.getInputStream()) {
            byte[] bytes = is.readAllBytes();
            return Image.getInstance(bytes);
        }
    }
}