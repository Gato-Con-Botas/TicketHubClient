package com.cyberleek.frontend.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class Formatters {
    private static final Locale MX_LOCALE = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.of("America/Mexico_City"));
    private static final DateTimeFormatter SHORT_DATE_FMT = DateTimeFormatter
            .ofPattern("dd/MM/yyyy");

    private Formatters() {}

    public static String formatMoney(BigDecimal amount) {
        if (amount == null) {
            return "$0.00 MXN";
        }
        return NumberFormat.getCurrencyInstance(MX_LOCALE).format(amount) + " MXN";
    }

    public static String formatInstant(Instant instant) {
        if (instant == null) {
            return "-";
        }
        return DATE_TIME_FMT.format(instant);
    }

    public static String formatDate(LocalDate date) {
        if (date == null) {
            return "-";
        }
        return SHORT_DATE_FMT.format(date);
    }

    public static String formatCountdown(int totalSeconds) {
        int safe = Math.max(0, totalSeconds);
        int mins = safe / 60;
        int secs = safe % 60;
        return String.format("%02d:%02d", mins, secs);
    }

    public static String formatPercent(double rate) {
        return String.format(MX_LOCALE, "%.1f%%", rate * 100.0);
    }

    public static String categoryLabel(String category) {
        if (category == null) return "";
        return switch (category) {
            case "CONCERT" -> "Concierto";
            case "RECITAL" -> "Recital";
            case "FESTIVAL" -> "Festival";
            case "THEATER" -> "Teatro";
            case "SPORTS" -> "Deportes";
            case "OTHER" -> "Otro";
            default -> category;
        };
    }

    public static String statusLabel(String status) {
        if (status == null) return "";
        return switch (status) {
            case "DRAFT" -> "Borrador";
            case "PUBLISHED" -> "Publicado";
            case "CANCELLED" -> "Cancelado";
            case "ACTIVE" -> "Activo";
            case "SUSPENDED" -> "Suspendido";
            case "VALID" -> "Válido";
            case "USED" -> "Usado";
            case "PAID" -> "Pagado";
            case "PENDING" -> "Pendiente";
            case "ISSUED" -> "Emitidos";
            default -> status;
        };
    }

    public static String roleLabel(String role) {
        if (role == null) return "";
        return switch (role) {
            case "BUYER" -> "Comprador";
            case "STAFF" -> "Personal de evento";
            case "ORGANIZER" -> "Organizador";
            case "ADMIN" -> "Administrador";
            default -> role;
        };
    }

    public static String zoneTypeLabel(String type) {
        if (type == null) return "";
        return switch (type) {
            case "NUMBERED" -> "Numerada";
            case "GENERAL" -> "General";
            default -> type;
        };
    }

    public static String ageRestrictionLabel(String ageRestriction) {
        if (ageRestriction == null || ageRestriction.isBlank()) return "Todas las edades";
        return switch (ageRestriction) {
            case "ALL_AGES" -> "Todas las edades";
            case "AGE_13_PLUS" -> "+13 años";
            case "AGE_16_PLUS" -> "+16 años";
            case "AGE_18_PLUS" -> "+18 años";
            default -> ageRestriction;
        };
    }
}
