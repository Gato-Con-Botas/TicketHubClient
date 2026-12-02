package com.cyberleek.frontend;

import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.InputValidator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormattersTest {

    @Test
    void formatsMoneyInMxnWithoutDoublePrecisionLoss() {
        BigDecimal price = new BigDecimal("2500.00");
        BigDecimal total = price.multiply(BigDecimal.valueOf(2));
        String formatted = Formatters.formatMoney(total);
        assertTrue(formatted.contains("5,000.00") || formatted.contains("5000.00"));
        assertTrue(formatted.endsWith("MXN"));
    }

    @Test
    void formatsCountdownMinutesAndSeconds() {
        assertEquals("10:00", Formatters.formatCountdown(600));
        assertEquals("00:59", Formatters.formatCountdown(59));
        assertEquals("00:00", Formatters.formatCountdown(-3));
    }

    @Test
    void formatsUtcInstantAndLocalDate() {
        String formattedInstant = Formatters.formatInstant(Instant.parse("2027-05-15T02:00:00Z"));
        assertTrue(formattedInstant.matches("\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}"));
        assertEquals("25/10/2026", Formatters.formatDate(LocalDate.parse("2026-10-25")));
    }

    @Test
    void formatsPercentFromOccupancyRate() {
        String pct = Formatters.formatPercent(0.2476);
        assertTrue(pct.contains("24") && pct.endsWith("%"));
    }

    @Test
    void translatesRolesAndZoneTypesToSpanish() {
        assertEquals("Comprador", Formatters.roleLabel("BUYER"));
        assertEquals("Personal de evento", Formatters.roleLabel("STAFF"));
        assertEquals("Organizador", Formatters.roleLabel("ORGANIZER"));
        assertEquals("Administrador", Formatters.roleLabel("ADMIN"));
        assertEquals("Numerada", Formatters.zoneTypeLabel("NUMBERED"));
        assertEquals("General", Formatters.zoneTypeLabel("GENERAL"));
    }

    @Test
    void validatesInputBoundsAgainstDatabaseSchema() {
        assertTrue(InputValidator.isValidEmail("ana.lopez@example.com"));
        assertFalse(InputValidator.isValidEmail("sin-arroba"));
        assertTrue(InputValidator.isValidEmail("a".repeat(250) + "@x.mx"));
        assertFalse(InputValidator.isValidEmail("a".repeat(251) + "@x.mx"));

        assertTrue(InputValidator.isWithinLength("Auditorio Telmex", 1, 160));
        assertFalse(InputValidator.isWithinLength("", 1, 160));

        assertTrue(InputValidator.isValidZonePrice(new BigDecimal("0.00")));
        assertTrue(InputValidator.isValidZonePrice(new BigDecimal("99999999.99")));
        assertFalse(InputValidator.isValidZonePrice(new BigDecimal("-1.00")));
        assertFalse(InputValidator.isValidZonePrice(new BigDecimal("100000000.00")));

        assertTrue(InputValidator.isValidZoneCapacity(1));
        assertTrue(InputValidator.isValidZoneCapacity(100_000));
        assertFalse(InputValidator.isValidZoneCapacity(0));
        assertFalse(InputValidator.isValidZoneCapacity(100_001));
    }
}
