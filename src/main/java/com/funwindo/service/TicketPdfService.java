package com.funwindo.service;

import com.funwindo.domain.entity.Booking;
import com.funwindo.domain.entity.Payment;
import com.funwindo.domain.entity.Ticket;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class TicketPdfService {

    private final QrCodeService qrCodeService;

    public TicketPdfService(QrCodeService qrCodeService) {
        this.qrCodeService = qrCodeService;
    }

    public byte[] generateBookingTicketsPdf(Booking booking, Payment payment, List<Ticket> tickets) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 32, 32, 32, 32);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Color navy = new Color(15, 23, 42);
            Color gold = new Color(212, 162, 58);
            Color funBlue = new Color(29, 78, 216);
            Color funOrange = new Color(249, 115, 22);
            Color slate = new Color(71, 85, 105);
            Color lightBg = new Color(248, 250, 252);

            Font brandFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, Color.WHITE);
            Font taglineFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 10, gold);
            Font headerSubFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.WHITE);
            Font h2Font = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, navy);
            Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, slate);
            Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 10, navy);
            Font boldValueFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, navy);
            Font smallFont = FontFactory.getFont(FontFactory.HELVETICA, 8, slate);

            // Top Brand Banner
            PdfPTable header = new PdfPTable(2);
            header.setWidthPercentage(100);
            header.setWidths(new float[]{65f, 35f});

            PdfPCell leftHeader = new PdfPCell();
            leftHeader.setBackgroundColor(navy);
            leftHeader.setPadding(16);
            leftHeader.setBorder(Rectangle.NO_BORDER);
            leftHeader.addElement(new Paragraph("FUNWINDO.COM", brandFont));
            leftHeader.addElement(new Paragraph("Luxury Is Finding You.", taglineFont));
            header.addCell(leftHeader);

            PdfPCell rightHeader = new PdfPCell();
            rightHeader.setBackgroundColor(funBlue);
            rightHeader.setPadding(16);
            rightHeader.setBorder(Rectangle.NO_BORDER);
            rightHeader.setVerticalAlignment(Element.ALIGN_MIDDLE);
            Paragraph pStatus = new Paragraph("OFFICIAL DIGITAL PASS", headerSubFont);
            pStatus.setAlignment(Element.ALIGN_RIGHT);
            Paragraph pRef = new Paragraph(booking.getBookingReference(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.WHITE));
            pRef.setAlignment(Element.ALIGN_RIGHT);
            rightHeader.addElement(pStatus);
            rightHeader.addElement(pRef);
            header.addCell(rightHeader);
            doc.add(header);

            // Accent bar
            PdfPTable bar = new PdfPTable(1);
            bar.setWidthPercentage(100);
            PdfPCell barCell = new PdfPCell();
            barCell.setBackgroundColor(funOrange);
            barCell.setFixedHeight(4f);
            barCell.setBorder(Rectangle.NO_BORDER);
            bar.addCell(barCell);
            doc.add(bar);

            doc.add(new Paragraph(" "));

            // Event & Booking Details Box
            PdfPTable summary = new PdfPTable(2);
            summary.setWidthPercentage(100);
            summary.setWidths(new float[]{50f, 50f});

            String eventDateStr = booking.getEventDateSnapshot() != null
                    ? booking.getEventDateSnapshot().format(DateTimeFormatter.ofPattern("dd MMMM yyyy"))
                    : "31 December 2026";
            String timeRange = (booking.getListing().getStartTime() != null ? booking.getListing().getStartTime().toString() : "20:00")
                    + " - " + (booking.getListing().getEndTime() != null ? booking.getListing().getEndTime().toString() : "01:30");

            addSummaryCell(summary, "EVENT", booking.getListing().getTitle(), labelFont, boldValueFont, lightBg);
            addSummaryCell(summary, "BOOKING STATUS", booking.getStatus().name(), labelFont, boldValueFont, lightBg);
            addSummaryCell(summary, "DATE & TIME", eventDateStr + " | " + timeRange, labelFont, valueFont, Color.WHITE);
            addSummaryCell(summary, "ATTENDEE NAME", booking.getCustomer().getFullName(), labelFont, boldValueFont, Color.WHITE);
            addSummaryCell(summary, "VENUE & ADDRESS", booking.getListing().getVenueName() + "\n" + booking.getListing().getFullAddress(), labelFont, valueFont, lightBg);
            addSummaryCell(summary, "PAYMENT REFERENCE", payment != null && payment.getGatewayPaymentId() != null ? payment.getGatewayPaymentId() : "VERIFIED", labelFont, valueFont, lightBg);
            addSummaryCell(summary, "ORGANIZER SUPPORT", booking.getOrganizer().getBrandName() + " | " + booking.getOrganizer().getContactPhone(), labelFont, valueFont, Color.WHITE);
            addSummaryCell(summary, "TOTAL PAID", "INR " + booking.getTotalAmount().toPlainString() + " (Incl. Taxes & Fees)", labelFont, boldValueFont, Color.WHITE);

            doc.add(summary);
            doc.add(new Paragraph(" "));

            Paragraph passesTitle = new Paragraph("ADMISSION TICKETS & UNIQUE QR CODES", h2Font);
            doc.add(passesTitle);
            doc.add(new Paragraph("Present each QR code at the entry gate. Each code is valid for a single check-in only.", smallFont));
            doc.add(new Paragraph(" "));

            for (Ticket ticket : tickets) {
                PdfPTable ticketCard = new PdfPTable(2);
                ticketCard.setWidthPercentage(100);
                ticketCard.setWidths(new float[]{72f, 28f});
                ticketCard.setKeepTogether(true);

                PdfPCell infoCell = new PdfPCell();
                infoCell.setPadding(12);
                infoCell.setBorderColor(gold);
                infoCell.setBorderWidth(1.2f);
                infoCell.setBackgroundColor(Color.WHITE);
                infoCell.addElement(new Paragraph("TICKET CODE: " + ticket.getTicketCode(), boldValueFont));
                infoCell.addElement(new Paragraph("PASS CATEGORY: " + ticket.getTicketTypeName(), valueFont));
                infoCell.addElement(new Paragraph("STATUS: " + ticket.getStatus().name(), labelFont));
                infoCell.addElement(new Paragraph("SECURITY TOKEN: " + ticket.getSignedToken().substring(0, Math.min(20, ticket.getSignedToken().length())) + "...", smallFont));
                if (booking.getListing().getEntryGateInstructions() != null) {
                    infoCell.addElement(new Paragraph("ENTRY INSTRUCTIONS: " + booking.getListing().getEntryGateInstructions(), smallFont));
                }
                ticketCard.addCell(infoCell);

                PdfPCell qrCell = new PdfPCell();
                qrCell.setPadding(8);
                qrCell.setBorderColor(gold);
                qrCell.setBorderWidth(1.2f);
                qrCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                qrCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
                byte[] qrBytes = qrCodeService.toPngBytes(ticket.getQrPayload(), 160);
                Image qrImg = Image.getInstance(qrBytes);
                qrImg.scaleToFit(105, 105);
                qrImg.setAlignment(Element.ALIGN_CENTER);
                qrCell.addElement(qrImg);
                ticketCard.addCell(qrCell);

                doc.add(ticketCard);
                doc.add(new Paragraph(" "));
            }

            Paragraph footer = new Paragraph(
                    "FunWindo.com | Luxury Is Finding You. | Support: support@funwindo.com | " +
                    "Cancellation, refund, and venue entry rules apply as accepted at checkout.",
                    smallFont
            );
            footer.setAlignment(Element.ALIGN_CENTER);
            doc.add(footer);

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate ticket PDF", e);
        }
    }

    private void addSummaryCell(PdfPTable table, String label, String val, Font labelFont, Font valFont, Color bg) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(bg);
        cell.setPadding(8);
        cell.setBorderColor(new Color(226, 232, 240));
        cell.addElement(new Paragraph(label, labelFont));
        cell.addElement(new Paragraph(val != null ? val : "-", valFont));
        table.addCell(cell);
    }
}
