package com.cyberleek.frontend.util;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Validaciones de entrada alineadas con las columnas de BD y contratos OpenAPI.
 */
public final class InputValidator {
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+$");
    private static final BigDecimal MAX_ZONE_PRICE = new BigDecimal("99999999.99");

    private InputValidator() {}

    public static boolean isValidEmail(String email) {
        return email != null && !email.isBlank() && email.length() <= 255
                && EMAIL_PATTERN.matcher(email).matches();
    }

    public static boolean isWithinLength(String value, int min, int max) {
        if (value == null) return false;
        int len = value.length();
        return len >= min && len <= max;
    }

    public static boolean isValidZonePrice(BigDecimal price) {
        return price != null
                && price.compareTo(BigDecimal.ZERO) >= 0
                && price.compareTo(MAX_ZONE_PRICE) <= 0;
    }

    public static boolean isValidZoneCapacity(int capacity) {
        return capacity >= 1 && capacity <= 100_000;
    }
}
