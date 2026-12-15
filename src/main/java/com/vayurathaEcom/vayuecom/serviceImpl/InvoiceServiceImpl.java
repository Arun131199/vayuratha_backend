package com.vayurathaEcom.vayuecom.serviceImpl;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import com.itextpdf.text.pdf.draw.LineSeparator;
import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enitity.OrderItem;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import com.vayurathaEcom.vayuecom.service.EmailService;
import com.vayurathaEcom.vayuecom.service.InvoiceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InvoiceServiceImpl implements InvoiceService {

    private final OrderRepository orderRepository;
    private final EmailService emailService;

    private static final Font TITLE_FONT = new Font(Font.FontFamily.HELVETICA, 20, Font.BOLD, new BaseColor(230, 162, 0));
    private static final Font HEADER_FONT = new Font(Font.FontFamily.HELVETICA, 11, Font.BOLD, BaseColor.WHITE);
    private static final Font LABEL_FONT = new Font(Font.FontFamily.HELVETICA, 9, Font.BOLD, BaseColor.GRAY);
    private static final Font NORMAL_FONT = new Font(Font.FontFamily.HELVETICA, 10, Font.NORMAL, BaseColor.BLACK);
    private static final Font BOLD_FONT = new Font(Font.FontFamily.HELVETICA, 11, Font.BOLD, BaseColor.BLACK);
    private static final BaseColor BRAND_COLOR = new BaseColor(230, 162, 0);
    private static final BigDecimal GST_RATE = new BigDecimal("18");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    @Override
    public byte[] generateOrderInvoice(String orderId) {
        Order order = orderRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));

        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(document, out);
            document.open();

            // ===== Header =====
            PdfPTable headerTable = new PdfPTable(2);
            headerTable.setWidthPercentage(100);
            headerTable.setWidths(new float[]{2, 1});

            PdfPCell brandCell = new PdfPCell();
            brandCell.setBorder(Rectangle.NO_BORDER);
            brandCell.addElement(new Paragraph("VAYURATHA", TITLE_FONT));
            brandCell.addElement(new Paragraph("Drone Services & E-commerce", NORMAL_FONT));
            headerTable.addCell(brandCell);

            PdfPCell invoiceCell = new PdfPCell();
            invoiceCell.setBorder(Rectangle.NO_BORDER);
            invoiceCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            Paragraph invoiceTitle = new Paragraph("TAX INVOICE", new Font(Font.FontFamily.HELVETICA, 16, Font.BOLD));
            invoiceTitle.setAlignment(Element.ALIGN_RIGHT);
            invoiceCell.addElement(invoiceTitle);
            invoiceCell.addElement(rightAligned("Invoice No: " + order.getOrderId()));
            invoiceCell.addElement(rightAligned("Date: " + order.getOrderedAt().format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a"))));
            headerTable.addCell(invoiceCell);

            document.add(headerTable);
            document.add(new Paragraph(" "));

            LineSeparator line = new LineSeparator();
            line.setLineColor(BRAND_COLOR);
            document.add(new Chunk(line));
            document.add(new Paragraph(" "));

            // ===== Bill To =====
            PdfPTable billTable = new PdfPTable(2);
            billTable.setWidthPercentage(100);

            PdfPCell billTo = new PdfPCell();
            billTo.setBorder(Rectangle.NO_BORDER);
            billTo.addElement(new Paragraph("BILL TO", LABEL_FONT));
            billTo.addElement(new Paragraph(order.getCustomerName(), BOLD_FONT));
            billTo.addElement(new Paragraph(order.getAddress(), NORMAL_FONT));
            billTo.addElement(new Paragraph(order.getCity() + ", " + order.getState() + " - " + order.getPostalCode(), NORMAL_FONT));
            billTo.addElement(new Paragraph(order.getCustomerMobile(), NORMAL_FONT));
            billTable.addCell(billTo);

            PdfPCell paymentInfo = new PdfPCell();
            paymentInfo.setBorder(Rectangle.NO_BORDER);
            paymentInfo.setHorizontalAlignment(Element.ALIGN_RIGHT);
            paymentInfo.addElement(rightLabel("PAYMENT STATUS"));
            paymentInfo.addElement(rightAlignedBold(order.getPaymentStatus().toString()));
            paymentInfo.addElement(rightLabel("ORDER STATUS"));
            paymentInfo.addElement(rightAlignedBold(order.getOrderStatus().toString()));
            billTable.addCell(paymentInfo);

            document.add(billTable);
            document.add(new Paragraph(" "));

            // ===== Items table =====
            PdfPTable table = new PdfPTable(4);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{4, 1, 1.5f, 1.5f});

            addHeaderCell(table, "ITEM");
            addHeaderCell(table, "QTY");
            addHeaderCell(table, "UNIT PRICE");
            addHeaderCell(table, "AMOUNT");

            for (OrderItem item : order.getItems()) {
                table.addCell(bodyCell(item.getProduct().getProductName(), Element.ALIGN_LEFT));
                table.addCell(bodyCell(String.valueOf(item.getQuantity()), Element.ALIGN_CENTER));
                table.addCell(bodyCell("Rs. " + item.getUnitPrice(), Element.ALIGN_RIGHT));
                table.addCell(bodyCell("Rs. " + item.getTotalPrice(), Element.ALIGN_RIGHT));
            }

            document.add(table);
            document.add(new Paragraph(" "));

            // ===== Total =====
            InvoiceAmounts amounts = calculateAmounts(order.getTotalAmount());
            PdfPTable totalTable = new PdfPTable(2);
            totalTable.setWidthPercentage(50);
            totalTable.setHorizontalAlignment(Element.ALIGN_RIGHT);

            addAmountRow(totalTable, "SUBTOTAL (BEFORE GST)", amounts.subtotal());
            addAmountRow(totalTable, "GST (18% INCLUDED)", amounts.gst());

            PdfPCell totalLabel = new PdfPCell(new Phrase("TOTAL AMOUNT", BOLD_FONT));
            totalLabel.setBorder(Rectangle.TOP);
            totalLabel.setBorderColor(BRAND_COLOR);
            totalTable.addCell(totalLabel);

            PdfPCell totalValue = new PdfPCell(new Phrase("Rs. " + formatAmount(amounts.total()), new Font(Font.FontFamily.HELVETICA, 13, Font.BOLD, BRAND_COLOR)));
            totalValue.setBorder(Rectangle.TOP);
            totalValue.setBorderColor(BRAND_COLOR);
            totalValue.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalTable.addCell(totalValue);

            document.add(totalTable);
            document.add(new Paragraph(" "));
            document.add(new Paragraph(" "));

            Paragraph footer = new Paragraph("This is a computer generated invoice and does not require a signature.",
                    new Font(Font.FontFamily.HELVETICA, 8, Font.ITALIC, BaseColor.GRAY));
            footer.setAlignment(Element.ALIGN_CENTER);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("The invoice could not be created. Please try again", e);
        }
    }

    @Override
    public void emailInvoice(String orderId) {
        Order order = orderRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));

        byte[] pdfBytes = generateOrderInvoice(orderId);

        InvoiceAmounts amounts = calculateAmounts(order.getTotalAmount());
        String products = order.getItems().stream()
                .map(item -> "  - " + item.getProduct().getProductName()
                        + " x " + item.getQuantity()
                        + " : Rs. " + formatAmount(item.getTotalPrice()))
                .collect(Collectors.joining("\n"));

        String subject = "Order Confirmed - " + orderId;
        String body = "Hi " + order.getCustomerName() + ",\n\n"
                + "Thank you for shopping with Vayuratha! Your order has been placed successfully.\n\n"
                + "Order ID       : " + orderId + "\n"
                + "Payment Status : " + order.getPaymentStatus().name().replace('_', ' ') + "\n\n"
                + "Products:\n" + products + "\n\n"
                + "Subtotal (before GST) : Rs. " + formatAmount(amounts.subtotal()) + "\n"
                + "GST (18% included)     : Rs. " + formatAmount(amounts.gst()) + "\n"
                + "Overall Amount         : Rs. " + formatAmount(amounts.total()) + "\n\n"
                + "Your detailed tax invoice is attached to this email.\n\n"
                + "Warm regards,\nTeam Vayuratha\nVayuratha Private Limited";

        emailService.sendEmailWithAttachment(order.getCustomerEmail(), subject, body, pdfBytes, "invoice_" + orderId + ".pdf");
    }

    private Paragraph rightAligned(String text) {
        Paragraph p = new Paragraph(text, NORMAL_FONT);
        p.setAlignment(Element.ALIGN_RIGHT);
        return p;
    }

    private Paragraph rightAlignedBold(String text) {
        Paragraph p = new Paragraph(text, BOLD_FONT);
        p.setAlignment(Element.ALIGN_RIGHT);
        return p;
    }

    private Paragraph rightLabel(String text) {
        Paragraph p = new Paragraph(text, LABEL_FONT);
        p.setAlignment(Element.ALIGN_RIGHT);
        return p;
    }

    private void addHeaderCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, HEADER_FONT));
        cell.setBackgroundColor(BRAND_COLOR);
        cell.setPadding(8);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        table.addCell(cell);
    }

    private PdfPCell bodyCell(String text, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, NORMAL_FONT));
        cell.setPadding(8);
        cell.setHorizontalAlignment(alignment);
        cell.setBorderColor(new BaseColor(230, 230, 230));
        return cell;
    }

    private void addAmountRow(PdfPTable table, String label, BigDecimal amount) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, NORMAL_FONT));
        PdfPCell amountCell = new PdfPCell(new Phrase("Rs. " + formatAmount(amount), NORMAL_FONT));
        labelCell.setBorder(Rectangle.NO_BORDER);
        amountCell.setBorder(Rectangle.NO_BORDER);
        amountCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(labelCell);
        table.addCell(amountCell);
    }

    private InvoiceAmounts calculateAmounts(BigDecimal total) {
        BigDecimal divisor = ONE_HUNDRED.add(GST_RATE);
        BigDecimal subtotal = total.multiply(ONE_HUNDRED).divide(divisor, 2, RoundingMode.HALF_UP);
        BigDecimal gst = total.subtract(subtotal).setScale(2, RoundingMode.HALF_UP);
        return new InvoiceAmounts(subtotal, gst, total.setScale(2, RoundingMode.HALF_UP));
    }

    private String formatAmount(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private record InvoiceAmounts(BigDecimal subtotal, BigDecimal gst, BigDecimal total) {
    }
}
