package com.cyberleek.frontend;

import com.cyberleek.frontend.util.Formatters;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
