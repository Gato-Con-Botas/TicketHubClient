package com.cyberleek.frontend;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.ReservationItem;
import com.cyberleek.frontend.model.User;
import com.cyberleek.frontend.service.StripeCheckoutService;
import com.cyberleek.frontend.util.StripeConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StripeCheckoutServiceTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void validatesStripeTestSecretKeysStrictly() {
        String validSecret = "sk_" + "test_" + "dummy_key_for_unit_test_123456";
        String publishable = "pk_" + "test_" + "dummy_key_for_unit_test_123456";
        String liveSecret = "sk_" + "live_" + "dummy_key_for_unit_test_123456";
        assertTrue(StripeConfig.isValidSecretKey(validSecret));
        assertFalse(StripeConfig.isValidSecretKey(publishable));
        assertFalse(StripeConfig.isValidSecretKey(liveSecret));
        assertFalse(StripeConfig.isValidSecretKey("sk_" + "test_short"));
        assertFalse(StripeConfig.isValidSecretKey(null));
        assertFalse(StripeConfig.isValidSecretKey("   "));
    }

    @Test
    void buildsHostedCheckoutFormBodyWithExactCentavosAndSpanishLocale() {
        ReservationItem item1 = new ReservationItem();
        item1.setZoneId(1L);
        item1.setZoneName("VIP");
        item1.setSeatId(10L);
        item1.setRowLabel("A");
        item1.setSeatNumber(5);
        item1.setQuantity(1);
        item1.setUnitPrice(new BigDecimal("2500.50"));

        ReservationItem item2 = new ReservationItem();
        item2.setZoneId(2L);
        item2.setZoneName("General");
        item2.setQuantity(2);
        item2.setUnitPrice(new BigDecimal("450.00"));

        Reservation reservation = new Reservation();
        reservation.setId(42L);
        reservation.setEventId(7L);
        reservation.setCurrency("MXN");
        reservation.setTotal(new BigDecimal("3400.50"));
        reservation.setItems(List.of(item1, item2));

        Event event = new Event();
        event.setId(7L);
        event.setTitle("Noche de Rock Nacional");

        User buyer = new User();
        buyer.setEmail("comprador@ejemplo.com");

        String formBody = StripeCheckoutService.buildCreateSessionFormBody(reservation, event, buyer);
        Map<String, String> parsed = decodeFormBody(formBody);

        assertEquals("payment", parsed.get("mode"));
        assertEquals("es-419", parsed.get("locale"));
        assertEquals("https://stripe.com/es-419", parsed.get("success_url"));
        assertEquals("https://stripe.com/es-419", parsed.get("cancel_url"));
        assertEquals("reservation_42", parsed.get("client_reference_id"));
        assertEquals("42", parsed.get("metadata[reservationId]"));
        assertEquals("comprador@ejemplo.com", parsed.get("customer_email"));

        assertEquals("mxn", parsed.get("line_items[0][price_data][currency]"));
        assertEquals("250050", parsed.get("line_items[0][price_data][unit_amount]"));
        assertEquals("1", parsed.get("line_items[0][quantity]"));
        assertTrue(parsed.get("line_items[0][price_data][product_data][name]").contains("Noche de Rock Nacional"));

        assertEquals("mxn", parsed.get("line_items[1][price_data][currency]"));
        assertEquals("45000", parsed.get("line_items[1][price_data][unit_amount]"));
        assertEquals("2", parsed.get("line_items[1][quantity]"));
    }

    @Test
    void parsesStripeCheckoutSessionStatusesCorrectly() throws Exception {
        JsonNode openNode = mapper.readTree("""
                {
                  "id": "cs_test_a1B2c3",
                  "url": "https://checkout.stripe.com/c/pay/cs_test_a1B2c3",
                  "status": "open",
                  "payment_status": "unpaid"
                }
                """);
        StripeCheckoutService.CheckoutSession openSession = StripeCheckoutService.parseSession(openNode);
        assertEquals("cs_test_a1B2c3", openSession.getId());
        assertEquals("https://checkout.stripe.com/c/pay/cs_test_a1B2c3", openSession.getUrl());
        assertEquals("open", openSession.getStatus());
        assertEquals("unpaid", openSession.getPaymentStatus());
        assertFalse(openSession.isPaid());
        assertFalse(openSession.isExpired());

        JsonNode paidNode = mapper.readTree("""
                {
                  "id": "cs_test_a1B2c3",
                  "url": null,
                  "status": "complete",
                  "payment_status": "paid"
                }
                """);
        StripeCheckoutService.CheckoutSession paidSession = StripeCheckoutService.parseSession(paidNode);
        assertTrue(paidSession.isPaid());
        assertFalse(paidSession.isExpired());

        JsonNode expiredNode = mapper.readTree("""
                {
                  "id": "cs_test_a1B2c3",
                  "url": null,
                  "status": "expired",
                  "payment_status": "unpaid"
                }
                """);
        StripeCheckoutService.CheckoutSession expiredSession = StripeCheckoutService.parseSession(expiredNode);
        assertFalse(expiredSession.isPaid());
        assertTrue(expiredSession.isExpired());
    }

    private static Map<String, String> decodeFormBody(String formBody) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String pair : formBody.split("&")) {
            int eq = pair.indexOf('=');
            String key = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
            String val = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            map.put(key, val);
        }
        return map;
    }
}
