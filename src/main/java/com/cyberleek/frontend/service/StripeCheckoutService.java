package com.cyberleek.frontend.service;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.ReservationItem;
import com.cyberleek.frontend.model.User;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cliente REST directo hacia la API oficial de Stripe Checkout (sin servidor web local).
 */
public class StripeCheckoutService {
    private static final String STRIPE_SESSIONS_URL = "https://api.stripe.com/v1/checkout/sessions";
    private static final String REDIRECT_URL = "https://stripe.com/es-419";
    private static final int MAX_PRODUCT_NAME_LENGTH = 200;

    private final HttpClient httpClient;
    private final ObjectMapper mapper = new ObjectMapper();

    public StripeCheckoutService() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    public static class CheckoutSession {
        private final String id;
        private final String url;
        private final String status;
        private final String paymentStatus;

        public CheckoutSession(String id, String url, String status, String paymentStatus) {
            this.id = id;
            this.url = url;
            this.status = status;
            this.paymentStatus = paymentStatus;
        }

        public String getId() {
            return id;
        }

        public String getUrl() {
            return url;
        }

        public String getStatus() {
            return status;
        }

        public String getPaymentStatus() {
            return paymentStatus;
        }

        public boolean isPaid() {
            return "complete".equalsIgnoreCase(status) && "paid".equalsIgnoreCase(paymentStatus);
        }

        public boolean isExpired() {
            return "expired".equalsIgnoreCase(status);
        }
    }

    public CheckoutSession createSession(String secretKey, Reservation reservation, Event event, User user) throws Exception {
        String formBody = buildCreateSessionFormBody(reservation, event, user);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(STRIPE_SESSIONS_URL))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + secretKey)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formBody, StandardCharsets.UTF_8))
                .build();

        return sendAndParseSession(req, "crear la sesión de pago en Stripe");
    }

    public CheckoutSession getSession(String secretKey, String sessionId) throws Exception {
        String encodedId = URLEncoder.encode(sessionId, StandardCharsets.UTF_8);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(STRIPE_SESSIONS_URL + "/" + encodedId))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + secretKey)
                .GET()
                .build();

        return sendAndParseSession(req, "consultar el estado del pago en Stripe");
    }

    public void expireSessionQuietly(String secretKey, String sessionId) {
        if (secretKey == null || sessionId == null || sessionId.isBlank()) {
            return;
        }
        try {
            String encodedId = URLEncoder.encode(sessionId, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(STRIPE_SESSIONS_URL + "/" + encodedId + "/expire"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + secretKey)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            httpClient.send(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
        }
    }

    private CheckoutSession sendAndParseSession(HttpRequest req, String actionDesc) throws Exception {
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        JsonNode root = mapper.readTree(resp.body());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String stripeMsg = root.path("error").path("message").asText("");
            if (stripeMsg.isBlank()) {
                stripeMsg = "Stripe respondió con HTTP " + resp.statusCode() + " al " + actionDesc + ".";
            }
            throw new IOException(stripeMsg);
        }
        return parseSession(root);
    }

    public static String buildCreateSessionFormBody(Reservation reservation, Event event, User user) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("mode", "payment");
        params.put("locale", "es-419");
        params.put("success_url", REDIRECT_URL);
        params.put("cancel_url", REDIRECT_URL);
        params.put("client_reference_id", "reservation_" + reservation.getId());
        params.put("metadata[reservationId]", String.valueOf(reservation.getId()));

        if (user != null && user.getEmail() != null && !user.getEmail().isBlank()) {
            params.put("customer_email", user.getEmail().trim());
        }

        String currency = (reservation.getCurrency() != null && !reservation.getCurrency().isBlank())
                ? reservation.getCurrency().trim().toLowerCase(Locale.ROOT)
                : "mxn";
        String eventTitle = (event != null && event.getTitle() != null && !event.getTitle().isBlank())
                ? event.getTitle().trim()
                : "Evento #" + reservation.getEventId();

        List<ReservationItem> items = reservation.getItems();
        if (items == null || items.isEmpty()) {
            addLineItem(params, 0, currency, toCentavos(reservation.getTotal()),
                    truncateName(eventTitle + " - Reserva #" + reservation.getId()), 1);
        } else {
            for (int i = 0; i < items.size(); i++) {
                ReservationItem item = items.get(i);
                int qty = Math.max(1, item.getQuantity());
                String itemName = truncateName(eventTitle + " - " + item.getDisplayLabel());
                addLineItem(params, i, currency, toCentavos(item.getUnitPrice()), itemName, qty);
            }
        }

        List<String> encodedPairs = new ArrayList<>(params.size());
        for (Map.Entry<String, String> entry : params.entrySet()) {
            encodedPairs.add(encode(entry.getKey()) + "=" + encode(entry.getValue()));
        }
        return String.join("&", encodedPairs);
    }

    public static CheckoutSession parseSession(JsonNode root) {
        return new CheckoutSession(
                root.path("id").asText(null),
                root.path("url").asText(null),
                root.path("status").asText(""),
                root.path("payment_status").asText("")
        );
    }

    private static void addLineItem(Map<String, String> params, int index, String currency,
                                    long unitAmountCentavos, String productName, int quantity) {
        String prefix = "line_items[" + index + "]";
        params.put(prefix + "[price_data][currency]", currency);
        params.put(prefix + "[price_data][unit_amount]", String.valueOf(unitAmountCentavos));
        params.put(prefix + "[price_data][product_data][name]", productName);
        params.put(prefix + "[quantity]", String.valueOf(quantity));
    }

    private static long toCentavos(BigDecimal amount) {
        if (amount == null) {
            return 0L;
        }
        return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static String truncateName(String value) {
        if (value.length() <= MAX_PRODUCT_NAME_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_PRODUCT_NAME_LENGTH - 3) + "...";
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
