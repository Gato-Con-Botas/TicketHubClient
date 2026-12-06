package com.cyberleek.frontend;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.ReservationItem;
import com.cyberleek.frontend.model.User;
import com.cyberleek.frontend.model.Venue;
import com.cyberleek.frontend.service.StripeWebCheckoutServer;
import com.cyberleek.frontend.util.StripeConfig;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StripeWebCheckoutServerTest {

    @Test
    void validatesOnlyStripeTestPublishableKeys() {
        assertTrue(StripeConfig.isValidPublishableKey("pk_test_51UBN49PfAuFWW1ixExampleKey123456"));
        assertFalse(StripeConfig.isValidPublishableKey("sk_test_51UBN49PfAuFWW1ixExampleKey123456"));
        assertFalse(StripeConfig.isValidPublishableKey("pk_live_51UBN49PfAuFWW1ixExampleKey123456"));
        assertFalse(StripeConfig.isValidPublishableKey("pk_test_short"));
        assertFalse(StripeConfig.isValidPublishableKey(null));
        assertFalse(StripeConfig.isValidPublishableKey("   "));
    }

    @Test
    void servesStripeElementsPageAndForwardsTokenOnPay() throws Exception {
        Reservation res = new Reservation();
        res.setId(77L);
        res.setEventId(1L);
        res.setSecondsRemaining(540);
        res.setTotal(new BigDecimal("1400.00"));
        ReservationItem item = new ReservationItem();
        item.setZoneName("Preferente");
        item.setSeatId(25L);
        item.setRowLabel("E");
        item.setSeatNumber(5);
        item.setQuantity(1);
        item.setUnitPrice(new BigDecimal("1400.00"));
        res.setItems(List.of(item));

        Event ev = new Event();
        ev.setId(1L);
        ev.setTitle("Noche de Rock Nacional");
        ev.setStartsAt(Instant.parse("2027-05-15T02:00:00Z"));
        Venue v = new Venue();
        v.setName("Auditorio Telmex");
        v.setCity("Zapopan");
        ev.setVenue(v);

        User buyer = new User();
        buyer.setName("Jorge Cobos");
        buyer.setEmail("jorge@ejemplo.com");

        String testPk = "pk_test_51UBN49PfAuFWW1ixTestPublishableKey";
        AtomicReference<String> receivedToken = new AtomicReference<>();

        try (StripeWebCheckoutServer server = new StripeWebCheckoutServer(
                testPk,
                res,
                ev,
                buyer,
                token -> {
                    receivedToken.set(token);
                    return StripeWebCheckoutServer.PayResponse.success(99L, "ISSUED", 1, "Compra aprobada");
                },
                () -> {}
        )) {
            HttpClient http = HttpClient.newHttpClient();

            HttpResponse<String> badNonce = http.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + "/checkout?nonce=wrong"))
                            .GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(403, badNonce.statusCode());

            HttpResponse<String> page = http.send(
                    HttpRequest.newBuilder(URI.create(server.getCheckoutUrl())).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, page.statusCode());
            assertTrue(page.body().contains("https://js.stripe.com/v3/"));
            assertTrue(page.body().contains(testPk));
            assertTrue(page.body().contains("Noche de Rock Nacional"));
            assertTrue(page.body().contains("1,400.00") || page.body().contains("1400.00"));

            HttpResponse<String> payRes = http.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + "/pay?nonce=" + server.getNonce()))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"paymentMethodToken\":\"pm_1RealTokenFromStripe\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, payRes.statusCode());
            assertEquals("pm_1RealTokenFromStripe", receivedToken.get());
            assertTrue(payRes.body().contains("\"ok\":true"));
            assertTrue(payRes.body().contains("\"purchaseId\":99"));
        }
    }
}
