package com.cyberleek.frontend;

import com.cyberleek.frontend.model.Ticket;
import com.cyberleek.frontend.model.User;
import com.cyberleek.frontend.util.TicketPdfExporter;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketPdfExporterTest {

    @TempDir
    Path tempDir;

    @Test
    void exportsValidPdfWithQrImageAndSpanishCharacters() throws Exception {
        BufferedImage img = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 120, 120);
        g.setColor(Color.BLACK);
        g.fillRect(20, 20, 80, 80);
        g.dispose();

        ByteArrayOutputStream pngOut = new ByteArrayOutputStream();
        ImageIO.write(img, "png", pngOut);

        Ticket ticket = new Ticket();
        ticket.setId("3f1c9a6e-6b2d-4c8e-9a51-2f0d7c1e4b10");
        ticket.setPurchaseId(42L);
        ticket.setStatus("VALID");
        ticket.setEventId(1L);
        ticket.setEventTitle("Noche de Rock Nacional — Edición Especial");
        ticket.setEventStartsAt(Instant.parse("2027-05-15T02:00:00Z"));
        ticket.setVenueName("Auditorio Telmex");
        ticket.setEventCity("Zapopan");
        ticket.setZoneName("Preferente");
        ticket.setSeatId(55L);
        ticket.setRowLabel("E");
        ticket.setSeatNumber(5);
        ticket.setIssuedAt(Instant.now());

        User buyer = new User();
        buyer.setName("Jorge Cobos");
        buyer.setEmail("jorge@ejemplo.com");

        Path out = tempDir.resolve("boleto-prueba.pdf");
        TicketPdfExporter.exportToPdf(ticket, pngOut.toByteArray(), buyer, out);

        assertTrue(Files.exists(out));
        byte[] pdfBytes = Files.readAllBytes(out);
        assertTrue(pdfBytes.length > 500);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5));

        try (PDDocument loaded = Loader.loadPDF(out.toFile())) {
            assertEquals(1, loaded.getNumberOfPages());
        }
    }
}
