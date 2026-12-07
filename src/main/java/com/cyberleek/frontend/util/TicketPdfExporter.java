package com.cyberleek.frontend.util;

import com.cyberleek.frontend.model.Ticket;
import com.cyberleek.frontend.model.User;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.font.encoding.WinAnsiEncoding;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class TicketPdfExporter {
    private static final Color DARK_HEADER = new Color(19, 20, 38);
    private static final Color CYAN_ACCENT = new Color(23, 162, 184);
    private static final Color CARD_BORDER = new Color(210, 214, 224);
    private static final Color ZONE_BG = new Color(243, 246, 250);
    private static final Color TEXT_DARK = new Color(26, 26, 46);
    private static final Color TEXT_MUTED = new Color(95, 102, 118);

    private TicketPdfExporter() {}

    public static void exportToPdf(Ticket ticket, byte[] qrPngBytes, User buyer, Path outputPath) throws IOException {
        if (ticket == null) {
            throw new IllegalArgumentException("El boleto no puede ser nulo");
        }
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            PDFont fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDFont fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont fontMono = new PDType1Font(Standard14Fonts.FontName.COURIER);

            float pageWidth = page.getMediaBox().getWidth();
            float pageHeight = page.getMediaBox().getHeight();
            float margin = 40f;
            float cardWidth = pageWidth - (margin * 2);
            float cardHeight = 330f;
            float cardTop = pageHeight - 60f;
            float cardBottom = cardTop - cardHeight;
            float headerHeight = 56f;
            float qrPanelWidth = 185f;
            float dividerX = margin + cardWidth - qrPanelWidth;

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                // Fondo y borde de la tarjeta del boleto
                cs.setNonStrokingColor(Color.WHITE);
                cs.addRect(margin, cardBottom, cardWidth, cardHeight);
                cs.fill();

                cs.setStrokingColor(CARD_BORDER);
                cs.setLineWidth(1.2f);
                cs.addRect(margin, cardBottom, cardWidth, cardHeight);
                cs.stroke();

                // Encabezado oscuro
                cs.setNonStrokingColor(DARK_HEADER);
                cs.addRect(margin, cardTop - headerHeight, cardWidth, headerHeight);
                cs.fill();

                drawText(cs, fontBold, 18, CYAN_ACCENT, margin + 20, cardTop - 34, "TICKETHUB");
                drawText(cs, fontRegular, 10, new Color(200, 206, 224), margin + 135, cardTop - 33, "BOLETO DIGITAL OFICIAL");

                // Badge de estado en encabezado
                String statusText = Formatters.statusLabel(ticket.getStatus()).toUpperCase();
                Color badgeColor = switch (ticket.getStatus() == null ? "" : ticket.getStatus()) {
                    case "VALID" -> new Color(27, 94, 32);
                    case "CANCELLED" -> new Color(153, 27, 27);
                    default -> new Color(180, 83, 9);
                };
                float badgeW = 92f;
                float badgeH = 22f;
                float badgeX = margin + cardWidth - badgeW - 18;
                float badgeY = cardTop - 39;
                cs.setNonStrokingColor(badgeColor);
                cs.addRect(badgeX, badgeY, badgeW, badgeH);
                cs.fill();
                drawText(cs, fontBold, 10, Color.WHITE, badgeX + 14, badgeY + 7, statusText);

                // Línea divisoria punteada antes del bloque QR
                cs.setStrokingColor(CARD_BORDER);
                cs.setLineDashPattern(new float[]{4, 4}, 0);
                cs.moveTo(dividerX, cardBottom + 14);
                cs.lineTo(dividerX, cardTop - headerHeight - 14);
                cs.stroke();
                cs.setLineDashPattern(new float[]{}, 0);

                // Columna izquierda: datos del evento y titular
                float leftX = margin + 20;
                float leftMaxW = dividerX - leftX - 18;
                float y = cardTop - headerHeight - 28;

                List<String> titleLines = wrapText(ticket.getEventTitle(), fontBold, 16, leftMaxW);
                for (int i = 0; i < Math.min(2, titleLines.size()); i++) {
                    drawText(cs, fontBold, 16, TEXT_DARK, leftX, y, titleLines.get(i));
                    y -= 20;
                }
                y -= 4;

                drawText(cs, fontRegular, 11, TEXT_MUTED, leftX, y,
                        "Fecha del evento: " + Formatters.formatInstant(ticket.getEventStartsAt()));
                y -= 17;

                String venueStr = (ticket.getVenueName() != null ? ticket.getVenueName() : "")
                        + (ticket.getEventCity() != null && !ticket.getEventCity().isBlank()
                        ? " - " + ticket.getEventCity() : "");
                List<String> venueLines = wrapText("Recinto: " + venueStr, fontRegular, 11, leftMaxW);
                for (int i = 0; i < Math.min(2, venueLines.size()); i++) {
                    drawText(cs, fontRegular, 11, TEXT_MUTED, leftX, y, venueLines.get(i));
                    y -= 16;
                }

                if (buyer != null) {
                    y -= 4;
                    String titular = buyer.getName()
                            + (buyer.getEmail() != null && !buyer.getEmail().isBlank() ? " (" + buyer.getEmail() + ")" : "");
                    drawText(cs, fontRegular, 10, TEXT_DARK, leftX, y, "Titular: " + titular);
                    y -= 18;
                } else {
                    y -= 6;
                }

                // Caja destacada de Zona y Asiento
                float zoneBoxH = 54f;
                float zoneBoxY = y - zoneBoxH + 10;
                cs.setNonStrokingColor(ZONE_BG);
                cs.addRect(leftX, zoneBoxY, leftMaxW, zoneBoxH);
                cs.fill();
                cs.setStrokingColor(CARD_BORDER);
                cs.setLineWidth(0.8f);
                cs.addRect(leftX, zoneBoxY, leftMaxW, zoneBoxH);
                cs.stroke();

                String zoneLine = "Zona: " + (ticket.getZoneName() != null ? ticket.getZoneName() : "-");
                if (ticket.getAccessGate() != null && !ticket.getAccessGate().isBlank()) {
                    zoneLine += "  |  Puerta: " + ticket.getAccessGate();
                }
                drawText(cs, fontBold, 12, TEXT_DARK, leftX + 12, zoneBoxY + 33, zoneLine);
                drawText(cs, fontBold, 13, CYAN_ACCENT, leftX + 12, zoneBoxY + 13,
                        ticket.getSeatDisplay());

                // Metadatos inferiores
                float footerY = cardBottom + 36;
                drawText(cs, fontRegular, 9, TEXT_MUTED, leftX, footerY,
                        "Compra #" + ticket.getPurchaseId() + "   |   Emitido: " + Formatters.formatInstant(ticket.getIssuedAt()));
                drawText(cs, fontMono, 8, TEXT_MUTED, leftX, footerY - 14,
                        "ID Boleto: " + ticket.getId());

                // Columna derecha: Imagen QR
                float qrSize = 142f;
                float qrX = dividerX + (qrPanelWidth - qrSize) / 2f;
                float qrY = cardBottom + 88f;

                if (qrPngBytes != null && qrPngBytes.length > 0) {
                    PDImageXObject qrImg = PDImageXObject.createFromByteArray(doc, qrPngBytes, "qr-" + ticket.getId() + ".png");
                    cs.drawImage(qrImg, qrX, qrY, qrSize, qrSize);
                } else {
                    cs.setStrokingColor(CARD_BORDER);
                    cs.addRect(qrX, qrY, qrSize, qrSize);
                    cs.stroke();
                    drawText(cs, fontRegular, 9, TEXT_MUTED, qrX + 26, qrY + qrSize / 2f, "QR no disponible");
                }

                drawText(cs, fontBold, 9, TEXT_DARK, dividerX + 20, qrY - 22, "Escanea este código en el acceso");
                drawText(cs, fontRegular, 8, TEXT_MUTED, dividerX + 25, qrY - 35, "Válido para un único ingreso");

                // Nota informativa debajo del boleto
                drawText(cs, fontRegular, 9, TEXT_MUTED, margin, cardBottom - 26,
                        "TicketHub - Conserva este comprobante digital. No compartas el código QR con terceros.");
            }

            doc.save(outputPath.toFile());
        }
    }

    private static void drawText(PDPageContentStream cs, PDFont font, float size, Color color,
                                 float x, float y, String text) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.setNonStrokingColor(color);
        cs.newLineAtOffset(x, y);
        cs.showText(sanitizeWinAnsi(text));
        cs.endText();
    }

    private static List<String> wrapText(String raw, PDFont font, float fontSize, float maxWidth) throws IOException {
        String text = sanitizeWinAnsi(raw);
        List<String> lines = new ArrayList<>();
        String[] words = text.split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String w : words) {
            String candidate = current.isEmpty() ? w : current + " " + w;
            float width = font.getStringWidth(candidate) / 1000f * fontSize;
            if (width > maxWidth && !current.isEmpty()) {
                lines.add(current.toString());
                current = new StringBuilder(w);
            } else {
                current = new StringBuilder(candidate);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    static String sanitizeWinAnsi(String input) {
        if (input == null) return "";
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); ) {
            int cp = input.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\n' || cp == '\r' || cp == '\t') {
                sb.append(' ');
            } else if (cp == '·') {
                sb.append(" - ");
            } else if (WinAnsiEncoding.INSTANCE.contains(cp)) {
                sb.appendCodePoint(cp);
            } else {
                sb.append('?');
            }
        }
        return sb.toString();
    }
}
