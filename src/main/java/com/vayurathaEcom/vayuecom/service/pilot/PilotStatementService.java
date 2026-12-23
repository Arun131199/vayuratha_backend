package com.vayurathaEcom.vayuecom.service.pilot;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotBonus;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayout;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotJobStatus;
import com.vayurathaEcom.vayuecom.repository.pilot.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.List;

/** One month of a pilot's earnings as a PDF. Days follow Indian time. */
@Service
@RequiredArgsConstructor
public class PilotStatementService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final Font TITLE = new Font(Font.FontFamily.HELVETICA, 17, Font.BOLD);
    private static final Font HEAD = new Font(Font.FontFamily.HELVETICA, 11, Font.BOLD);
    private static final Font BOLD = new Font(Font.FontFamily.HELVETICA, 9.5f, Font.BOLD);
    private static final Font TEXT = new Font(Font.FontFamily.HELVETICA, 9.5f);
    private static final Font SMALL = new Font(Font.FontFamily.HELVETICA, 8, Font.NORMAL, BaseColor.DARK_GRAY);

    private final PilotRepository pilotRepository;
    private final PilotJobRepository jobRepository;
    private final PilotBonusRepository bonusRepository;
    private final PilotPayoutRepository payoutRepository;
    private final PilotPayoutAccountRepository accountRepository;

    @Transactional(readOnly = true)
    public byte[] pdf(Long pilotId, String monthText) {
        Pilot pilot = pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Partner account not found"));
        YearMonth month = month(monthText);
        LocalDateTime from = PilotBonusService.serverTime(month.atDay(1)), to = PilotBonusService.serverTime(month.plusMonths(1).atDay(1));

        List<ServiceEnrollment> jobs = jobRepository.findByAssignedPilotIdOrderByCreatedAtDesc(pilotId).stream()
                .filter(e -> e.getPilotJobStatus() == PilotJobStatus.COMPLETED && in(e.getJobCompletedAt(), from, to))
                .sorted(Comparator.comparing(ServiceEnrollment::getJobCompletedAt)).toList();
        List<PilotBonus> bonuses = bonusRepository.findByPilotIdOrderByEarnedAtDesc(pilotId).stream()
                .filter(b -> in(b.getEarnedAt(), from, to)).toList().reversed();
        List<PilotPayout> payouts = payoutRepository.findByPilotIdOrderByCreatedAtDesc(pilotId).stream()
                .filter(p -> p.getStatus() == PilotPayout.Status.PAID && in(p.getPaidAt(), from, to)).toList().reversed();

        BigDecimal jobTotal = jobs.stream().map(e -> or0(e.getPilotPayout())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal bonusTotal = bonuses.stream().map(PilotBonus::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paidTotal = payouts.stream().map(PilotPayout::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph("V1 Operators by Vayuratha", BOLD));
            doc.add(new Paragraph("Earnings statement: " + month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)), TITLE));
            doc.add(gap(new Paragraph("Name: " + pilot.getFullName() + "\nMobile: " + pilot.getMobile()
                    + accountRepository.findByPilotId(pilotId).map(a -> a.getPan() == null || a.getPan().length() < 4 ? ""
                    : "\nPAN: XXXXXX" + a.getPan().substring(a.getPan().length() - 4)).orElse(""), TEXT)));

            PdfPTable sum = table(3, 1);
            row(sum, TEXT, "Jobs completed (" + jobs.size() + ")", money(jobTotal));
            row(sum, TEXT, "Bonus", money(bonusTotal));
            row(sum, BOLD, "Total earned", money(jobTotal.add(bonusTotal)));
            row(sum, TEXT, "Paid to you this month", money(paidTotal));
            doc.add(sum);

            doc.add(gap(new Paragraph("Jobs", HEAD)));
            if (jobs.isEmpty()) doc.add(new Paragraph("No completed jobs in this month.", TEXT));
            else {
                PdfPTable t = table(2, 2, 4, 2);
                row(t, BOLD, "Date", "Booking", "Service", "Amount");
                t.setHeaderRows(1);
                for (ServiceEnrollment e : jobs) {
                    row(t, TEXT, day(e.getJobCompletedAt()), e.getServiceEnrollmentId(), e.getServiceName(), money(or0(e.getPilotPayout())));
                }
                doc.add(t);
            }
            if (!bonuses.isEmpty()) {
                doc.add(gap(new Paragraph("Bonus", HEAD)));
                PdfPTable t = table(2, 6, 2);
                for (PilotBonus b : bonuses) {
                    row(t, TEXT, day(b.getEarnedAt()), b.getJobs() + " jobs in the week from " + b.getWeekStart().format(DAY), money(b.getAmount()));
                }
                doc.add(t);
            }
            if (!payouts.isEmpty()) {
                doc.add(gap(new Paragraph("Payments sent to you", HEAD)));
                PdfPTable t = table(2, 3, 3, 2);
                row(t, BOLD, "Date", "Bank reference", "Sent to", "Amount");
                for (PilotPayout p : payouts) row(t, TEXT, day(p.getPaidAt()), p.getUtr(), p.getDestination(), money(p.getAmount()));
                doc.add(t);
            }
            doc.add(gap(new Paragraph("Payments can include jobs of an earlier month, so the amounts may differ. This is a record of your earnings, "
                    + "not a tax certificate. Created on " + day(LocalDateTime.now()) + ".", SMALL)));
            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not create the statement", e);
        }
        return out.toByteArray();
    }

    private static YearMonth month(String text) {
        try {
            YearMonth m = YearMonth.parse(text == null ? "" : text);
            if (!m.isAfter(YearMonth.now(PilotBonusService.IST)) && m.getYear() >= 2020) return m;
        } catch (DateTimeParseException ignored) {
            // answered below
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a month up to this month");
    }

    private static boolean in(LocalDateTime t, LocalDateTime from, LocalDateTime to) {
        return t != null && !t.isBefore(from) && t.isBefore(to);
    }

    private static String day(LocalDateTime serverTime) {
        return PilotBonusService.indianTime(serverTime).format(DAY);
    }

    private static BigDecimal or0(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /** "Rs." because the PDF's built-in font has no rupee sign. */
    private static String money(BigDecimal v) {
        return "Rs. " + String.format(Locale.ENGLISH, "%,.2f", v);
    }

    private static PdfPTable table(float... widths) {
        PdfPTable t = new PdfPTable(widths);
        t.setWidthPercentage(100);
        t.setSpacingBefore(6);
        return t;
    }

    /** The last column is an amount. */
    private static void row(PdfPTable t, Font font, String... values) {
        for (int i = 0; i < values.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(values[i] == null ? "-" : values[i], font));
            c.setPadding(5);
            c.setBorder(Rectangle.BOTTOM);
            c.setBorderColor(BaseColor.LIGHT_GRAY);
            if (i == values.length - 1) c.setHorizontalAlignment(Element.ALIGN_RIGHT);
            t.addCell(c);
        }
    }

    private static Paragraph gap(Paragraph p) {
        p.setSpacingBefore(14);
        return p;
    }
}
