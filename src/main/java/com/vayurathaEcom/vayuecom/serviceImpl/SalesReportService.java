package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.enums.OrderStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentType;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Sales, GST, refunds and pilot payouts between two dates, for the auditor.
 * A sale counts on the day it was made and a refund on the day it was paid back, so a cancelled sale shows in both.
 * Amounts already include GST. SALES_REPORT_VIEW opens all of it.
 */
@Service
@RequiredArgsConstructor
public class SalesReportService {

    private static final BigDecimal HUNDRED = new BigDecimal(100);

    private final EntityManager em;

    // The invoice and the service checkout both use 18%. Courses and RPC have no GST in the app, so 0 until it is set
    @Value("${report.gst.store:18}") private BigDecimal storeGst;
    @Value("${report.gst.service:18}") private BigDecimal serviceGst;
    @Value("${report.gst.course:0}") private BigDecimal courseGst;
    @Value("${report.gst.rpc:0}") private BigDecimal rpcGst;

    /** One line of the summary. gst and taxable are for sales minus refunds. */
    public record Line(String source, int count, BigDecimal sales, BigDecimal refunds, BigDecimal gstRate, BigDecimal taxable, BigDecimal gst) {}

    /** net = sales - refunds - GST - pilot payouts. handRefunds: orders set to Returned/Refunded by hand, with no refund amount saved. */
    public record Summary(LocalDate from, LocalDate to, List<Line> lines, BigDecimal sales, BigDecimal refunds, BigDecimal gst,
                          BigDecimal payouts, BigDecimal net, long handRefunds) {}

    private record Entry(String source, boolean refund, LocalDateTime at, String code, String customer, String item, String payment, BigDecimal amount) {}

    private record Payout(LocalDateTime at, String pilot, Integer jobs, String utr, BigDecimal amount) {}

    private record Data(Summary summary, List<Entry> entries, List<Payout> payouts) {}

    @Transactional(readOnly = true)
    public Summary summary(LocalDate from, LocalDate to) {
        return load(from, to).summary();
    }

    private Data load(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The start date must be on or before the end date");
        if (from.plusYears(1).isBefore(to)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose one year or less");
        LocalDateTime start = DashboardInsightsService.startOf(from), end = DashboardInsightsService.startOf(to.plusDays(1));

        List<Entry> entries = new ArrayList<>();
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        long byHand = 0;
        rates.put("Store", storeGst);
        for (Object[] r : rows("select e.orderedAt, e.orderId, e.customerName, e.totalAmount, e.paymentStatus, e.paymentType, e.orderStatus, e.refundedAt from Order e where e.orderedAt >= :from and e.orderedAt < :to order by e.orderedAt", start, end)) {
            boolean cod = r[5] == PaymentType.CASH_ON_DELIVERY;
            boolean paid = r[4] == PaymentStatus.SUCCESS || r[4] == PaymentStatus.REFUNDED
                    || (cod && Set.of(OrderStatus.DELIVERED, OrderStatus.RETURNED, OrderStatus.REFUNDED).contains(r[6]));
            if (!paid) continue;
            entries.add(entry("Store", false, r, "Products", cod ? "Cash on delivery" : "Online"));
            if (r[7] == null && (r[6] == OrderStatus.RETURNED || r[6] == OrderStatus.REFUNDED)) byHand++;
        }
        for (Object[] r : rows("select e.refundedAt, e.orderId, e.customerName, coalesce(e.refundAmount, e.totalAmount) from Order e where e.refundedAt >= :from and e.refundedAt < :to order by e.refundedAt", start, end))
            entries.add(entry("Store", true, r, "Products", "Refund"));
        rates.put("Services", serviceGst);
        for (Object[] r : rows("select e.createdAt, e.serviceEnrollmentId, e.fullName, e.amount, e.serviceName from ServiceEnrollment e where e.createdAt >= :from and e.createdAt < :to and e.paymentStatus in ('PAID', 'REFUNDED') order by e.createdAt", start, end))
            entries.add(entry("Services", false, r, String.valueOf(r[4]), "Online"));
        for (Object[] r : rows("select e.refundedAt, e.serviceEnrollmentId, e.fullName, e.refundAmount, e.serviceName from ServiceEnrollment e where e.refundedAt >= :from and e.refundedAt < :to order by e.refundedAt", start, end))
            entries.add(entry("Services", true, r, String.valueOf(r[4]), "Refund"));
        rates.put("Courses", courseGst);
        for (Object[] r : rows("select e.enrolledAt, e.enrollmentId, e.fullName, coalesce(e.amountPaid, c.coursePrice), c.courseName from CourseEnrollment e join e.course c where e.enrolledAt >= :from and e.enrolledAt < :to and e.paymentStatus in (SUCCESS, REFUNDED) order by e.enrolledAt", start, end))
            entries.add(entry("Courses", false, r, String.valueOf(r[4]), "Online"));
        rates.put("RPC", rpcGst);
        for (Object[] r : rows("select e.createdAt, e.enrollmentId, e.username, e.amountPaid from RpcEnroll e where e.createdAt >= :from and e.createdAt < :to and e.paymentStatus in (SUCCESS, REFUNDED) order by e.createdAt", start, end))
            entries.add(entry("RPC", false, r, "RPC course", "Paid"));
        List<Payout> payouts = new ArrayList<>();
        for (Object[] r : rows("select p.paidAt, l.fullName, p.jobCount, p.utr, p.amount from PilotPayout p left join Pilot l on l.id = p.pilotId where p.status = PAID and p.paidAt >= :from and p.paidAt < :to order by p.paidAt", start, end))
            payouts.add(new Payout((LocalDateTime) r[0], (String) r[1], (Integer) r[2], (String) r[3], money(r[4])));

        List<Line> lines = new ArrayList<>();
        rates.forEach((source, rate) -> {
            List<Entry> sold = entries.stream().filter(e -> e.source().equals(source) && !e.refund()).toList();
            BigDecimal sales = sum(sold), refunds = sum(entries.stream().filter(e -> e.source().equals(source) && e.refund()).toList());
            BigDecimal kept = sales.subtract(refunds), taxable = beforeGst(kept, rate);
            lines.add(new Line(source, sold.size(), sales, refunds, rate, taxable, kept.subtract(taxable)));
        });
        BigDecimal sales = total(lines.stream().map(Line::sales).toList()), refunds = total(lines.stream().map(Line::refunds).toList());
        BigDecimal gst = total(lines.stream().map(Line::gst).toList()), paidOut = total(payouts.stream().map(Payout::amount).toList());
        return new Data(new Summary(from, to, lines, sales, refunds, gst, paidOut,
                sales.subtract(refunds).subtract(gst).subtract(paidOut), byHand), entries, payouts);
    }

    @Transactional(readOnly = true)
    public byte[] excel(LocalDate from, LocalDate to) {
        Data d = load(from, to);
        Summary s = d.summary();
        try (Workbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle bold = book.createCellStyle();
            Font font = book.createFont();
            font.setBold(true);
            bold.setFont(font);
            CellStyle rupees = book.createCellStyle();
            rupees.setDataFormat(book.createDataFormat().getFormat("#,##0.00"));

            Sheet sum = book.createSheet("Summary");
            row(sum, bold, rupees, "Sales report", from + " to " + to);
            sum.createRow(1);
            header(sum, bold, "Source", "Number of sales", "Sales (with GST)", "Refunds", "GST %", "Taxable value", "GST");
            for (Line l : s.lines()) row(sum, null, rupees, l.source(), l.count(), l.sales(), l.refunds(), l.gstRate(), l.taxable(), l.gst());
            row(sum, bold, rupees, "Total", null, s.sales(), s.refunds(), null, s.sales().subtract(s.refunds()).subtract(s.gst()), s.gst());
            row(sum, null, rupees);
            row(sum, null, rupees, "Pilot payouts", null, s.payouts());
            row(sum, bold, rupees, "Net (sales - refunds - GST - payouts)", null, s.net());
            row(sum, null, rupees);
            row(sum, null, rupees, "Cash on delivery counts once delivered. For older course bookings the paid amount was not saved, so they use today's price.");
            row(sum, null, rupees, "GST 0% means the rate is not set in the app. Please check with your auditor.");
            if (s.handRefunds() > 0) row(sum, bold, rupees, s.handRefunds() + " store order(s) were marked Returned or Refunded by hand. Their refund is not counted here.");

            Sheet tx = book.createSheet("Transactions");
            header(tx, bold, "Date", "Source", "Type", "ID", "Customer", "Item", "Payment", "Amount", "Taxable value", "GST");
            Map<String, BigDecimal> rates = new HashMap<>();
            s.lines().forEach(l -> rates.put(l.source(), l.gstRate()));
            for (Entry e : d.entries()) {
                BigDecimal amount = e.refund() ? e.amount().negate() : e.amount(), taxable = beforeGst(amount, rates.get(e.source()));
                row(tx, null, rupees, DashboardInsightsService.toIst(e.at()).toString(), e.source(), e.refund() ? "Refund" : "Sale", e.code(),
                        e.customer(), e.item(), e.payment(), amount, taxable, amount.subtract(taxable));
            }

            Sheet pay = book.createSheet("Pilot payouts");
            header(pay, bold, "Date", "Pilot", "Jobs", "UTR", "Amount");
            for (Payout p : d.payouts()) row(pay, null, rupees, DashboardInsightsService.toIst(p.at()).toString(), p.pilot(), p.jobs(), p.utr(), p.amount());

            int[][] widths = {{38, 16, 18, 14, 8, 16, 14}, {12, 10, 9, 16, 24, 28, 18, 14, 14, 12}, {12, 26, 8, 24, 14}};
            for (int i = 0; i < widths.length; i++)
                for (int c = 0; c < widths[i].length; c++) book.getSheetAt(i).setColumnWidth(c, widths[i][c] * 256);
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("The report could not be made. Please try again", e);
        }
    }

    private static void header(Sheet sheet, CellStyle bold, Object... values) {
        row(sheet, bold, bold, values);
    }

    /** Text goes in as text, so a customer name that starts with = is never run as a formula. */
    private static void row(Sheet sheet, CellStyle text, CellStyle number, Object... values) {
        Row row = sheet.createRow(sheet.getPhysicalNumberOfRows());
        for (int i = 0; i < values.length; i++) {
            if (values[i] == null) continue;
            Cell cell = row.createCell(i);
            if (values[i] instanceof BigDecimal n) {
                cell.setCellValue(n.doubleValue());
                cell.setCellStyle(number);
            } else if (values[i] instanceof Integer n) {
                cell.setCellValue(n);
            } else {
                cell.setCellValue(values[i].toString());
                if (text != null) cell.setCellStyle(text);
            }
        }
    }

    private static Entry entry(String source, boolean refund, Object[] r, String item, String payment) {
        return new Entry(source, refund, (LocalDateTime) r[0], (String) r[1], (String) r[2], item, payment, money(r[3]));
    }

    private static BigDecimal beforeGst(BigDecimal amount, BigDecimal rate) {
        return amount.multiply(HUNDRED).divide(HUNDRED.add(rate), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(Object value) {
        return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }

    private static BigDecimal sum(List<Entry> entries) {
        return total(entries.stream().map(Entry::amount).toList());
    }

    private static BigDecimal total(List<BigDecimal> amounts) {
        return amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<Object[]> rows(String jpql, LocalDateTime from, LocalDateTime to) {
        return em.createQuery(jpql, Object[].class).setParameter("from", from).setParameter("to", to).getResultList();
    }
}
