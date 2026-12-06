package com.student.billhistory.service;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import com.student.billhistory.dto.BillDTO;
import com.student.billhistory.dto.PaymentDTO;
import com.student.billhistory.dto.StudentDTO;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ReceiptService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    public byte[] generateReceipt(StudentDTO student, BillDTO bill) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 50, 50, 50, 50);
            PdfWriter.getInstance(document, baos);
            document.open();

            // Title
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, BaseColor.DARK_GRAY);
            Paragraph title = new Paragraph("FEE RECEIPT", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(10);
            document.add(title);

            // Subtitle
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 12, BaseColor.GRAY);
            Paragraph subtitle = new Paragraph("University Fee Management System", subtitleFont);
            subtitle.setAlignment(Element.ALIGN_CENTER);
            subtitle.setSpacingAfter(20);
            document.add(subtitle);

            // Receipt Info Table
            PdfPTable infoTable = new PdfPTable(4);
            infoTable.setWidthPercentage(100);
            infoTable.setWidths(new float[]{1.5f, 2f, 1.5f, 2f});
            infoTable.setSpacingAfter(20);

            addCell(infoTable, "Receipt No:", bill.getPayments().isEmpty() ? "N/A" : bill.getPayments().get(0).getReceiptNumber(), true);
            addCell(infoTable, "Date:", java.time.LocalDate.now().format(DATE_FORMATTER), false);
            addCell(infoTable, "Student ID:", student.getId(), true);
            addCell(infoTable, "Name:", student.getName(), false);
            addCell(infoTable, "Course:", student.getCourse(), true);
            addCell(infoTable, "Email:", student.getEmail(), false);
            addCell(infoTable, "Bill Description:", bill.getDescription(), true);
            addCell(infoTable, "Bill ID:", bill.getId(), false);

            document.add(infoTable);

            // Payments Table
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, BaseColor.DARK_GRAY);
            Paragraph paymentTitle = new Paragraph("Payment Details", sectionFont);
            paymentTitle.setSpacingBefore(10);
            paymentTitle.setSpacingAfter(10);
            document.add(paymentTitle);

            List<PaymentDTO> payments = bill.getPayments();
            if (payments != null && !payments.isEmpty()) {
                PdfPTable paymentTable = new PdfPTable(5);
                paymentTable.setWidthPercentage(100);
                paymentTable.setWidths(new float[]{1f, 1.5f, 1.5f, 1.5f, 1.5f});
                paymentTable.setSpacingAfter(15);

                // Header
                addHeaderCell(paymentTable, "Receipt No.");
                addHeaderCell(paymentTable, "Date & Time");
                addHeaderCell(paymentTable, "Amount");
                addHeaderCell(paymentTable, "Mode");
                addHeaderCell(paymentTable, "Transaction ID");

                BigDecimal totalPaid = BigDecimal.ZERO;
                for (PaymentDTO payment : payments) {
                    addCell(paymentTable, payment.getReceiptNumber(), false);
                    addCell(paymentTable, payment.getPaymentDate().format(DATETIME_FORMATTER), false);
                    addCell(paymentTable, "₹" + payment.getAmount().toString(), false);
                    addCell(paymentTable, payment.getPaymentMode(), false);
                    addCell(paymentTable, payment.getTransactionId(), false);
                    totalPaid = totalPaid.add(payment.getAmount());
                }

                // Total row
                PdfPCell totalLabel = new PdfPCell(new Phrase("Total Paid", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10)));
                totalLabel.setColspan(2);
                totalLabel.setBackgroundColor(BaseColor.LIGHT_GRAY);
                totalLabel.setPadding(8);
                paymentTable.addCell(totalLabel);

                PdfPCell totalAmount = new PdfPCell(new Phrase("₹" + totalPaid.toString(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10)));
                totalAmount.setColspan(3);
                totalAmount.setBackgroundColor(BaseColor.LIGHT_GRAY);
                totalAmount.setPadding(8);
                totalAmount.setHorizontalAlignment(Element.ALIGN_RIGHT);
                paymentTable.addCell(totalAmount);

                document.add(paymentTable);
            } else {
                Paragraph noPayment = new Paragraph("No payments made for this bill.", FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 11, BaseColor.GRAY));
                noPayment.setAlignment(Element.ALIGN_CENTER);
                noPayment.setSpacingAfter(15);
                document.add(noPayment);
            }

            // Summary Table
            Font summaryFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, BaseColor.DARK_GRAY);
            Paragraph summaryTitle = new Paragraph("Bill Summary", summaryFont);
            summaryTitle.setSpacingBefore(10);
            summaryTitle.setSpacingAfter(10);
            document.add(summaryTitle);

            PdfPTable summaryTable = new PdfPTable(2);
            summaryTable.setWidthPercentage(100);
            summaryTable.setWidths(new float[]{3f, 1f});
            summaryTable.setSpacingAfter(20);

            addSummaryRow(summaryTable, "Total Bill Amount", "₹" + bill.getTotalAmount().toString());
            addSummaryRow(summaryTable, "Total Paid", "₹" + bill.getPaidAmount().toString());
            addSummaryRow(summaryTable, "Due Amount", "₹" + bill.getDueAmount().toString());
            
            PdfPCell statusLabel = new PdfPCell(new Phrase("Status", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10)));
            statusLabel.setBackgroundColor(BaseColor.LIGHT_GRAY);
            statusLabel.setPadding(8);
            summaryTable.addCell(statusLabel);
            
            PdfPCell statusValue = new PdfPCell(new Phrase(bill.getStatus().toString(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10)));
            statusValue.setBackgroundColor(BaseColor.LIGHT_GRAY);
            statusValue.setPadding(8);
            summaryTable.addCell(statusValue);

            document.add(summaryTable);

            // Footer
            Font footerFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9, BaseColor.GRAY);
            Paragraph footer = new Paragraph("This is a computer-generated receipt. No signature required.", footerFont);
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(30);
            document.add(footer);

            Paragraph footer2 = new Paragraph("Thank you for your payment!", footerFont);
            footer2.setAlignment(Element.ALIGN_CENTER);
            document.add(footer2);

            document.close();
            return baos.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Error generating receipt PDF", e);
        }
    }

    private void addCell(PdfPTable table, String label, String value, boolean bold) {
        Font labelFont = bold ? FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10) : FontFactory.getFont(FontFactory.HELVETICA, 10);
        Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 10);
        
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBorder(Rectangle.NO_BORDER);
        labelCell.setPadding(5);
        table.addCell(labelCell);
        
        PdfPCell valueCell = new PdfPCell(new Phrase(value, valueFont));
        valueCell.setBorder(Rectangle.NO_BORDER);
        valueCell.setPadding(5);
        table.addCell(valueCell);
    }

    private void addCell(PdfPTable table, String value, boolean bold) {
        Font font = bold ? FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10) : FontFactory.getFont(FontFactory.HELVETICA, 10);
        PdfPCell cell = new PdfPCell(new Phrase(value, font));
        cell.setBorder(Rectangle.BOX);
        cell.setPadding(8);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private void addHeaderCell(PdfPTable table, String value) {
        PdfPCell cell = new PdfPCell(new Phrase(value, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, BaseColor.WHITE)));
        cell.setBackgroundColor(BaseColor.DARK_GRAY);
        cell.setPadding(8);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private void addSummaryRow(PdfPTable table, String label, String value) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, FontFactory.getFont(FontFactory.HELVETICA, 10)));
        labelCell.setBorder(Rectangle.BOX);
        labelCell.setPadding(8);
        table.addCell(labelCell);
        
        PdfPCell valueCell = new PdfPCell(new Phrase(value, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10)));
        valueCell.setBorder(Rectangle.BOX);
        valueCell.setPadding(8);
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(valueCell);
    }
}