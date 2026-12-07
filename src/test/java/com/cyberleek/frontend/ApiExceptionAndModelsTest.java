package com.cyberleek.frontend;

import com.cyberleek.frontend.model.AdminSummary;
import com.cyberleek.frontend.model.CheckoutSessionResponse;
import com.cyberleek.frontend.model.EventSales;
import com.cyberleek.frontend.model.Purchase;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.Ticket;
import com.cyberleek.frontend.service.ApiClient;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.AuthService;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.service.InventoryService;
import com.cyberleek.frontend.service.PurchaseService;
import com.cyberleek.frontend.service.TicketService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiExceptionAndModelsTest {

    private final ApiClient client = new ApiClient("http://localhost:8080/api/v1");

    @Test
    void parsesApiExceptionCodeMessageAndDetails() throws Exception {
        String json = """
                {
                  "code": "SEAT_UNAVAILABLE",
                  "message": "Asiento ya no disponible",
                  "details": { "unavailableSeatIds": [9004] }
                }
                """;
        JsonNode node = client.getMapper().readTree(json);
        ApiException ex = new ApiException(409, node);

        assertEquals(409, ex.getStatus());
        assertEquals("SEAT_UNAVAILABLE", ex.getCode());
        assertEquals("Asiento ya no disponible", ex.getMessage());
        assertEquals(9004L, ex.getDetails().get("unavailableSeatIds").get(0).asLong());
    }

    @Test
    void parsesReservationWithBigDecimalAndSecondsRemaining() throws Exception {
        String json = """
                {
                  "id": 5001,
                  "userId": 101,
                  "eventId": 12,
                  "status": "ACTIVE",
                  "createdAt": "2026-10-26T15:40:00Z",
                  "expiresAt": "2026-10-26T15:50:00Z",
                  "secondsRemaining": 600,
                  "total": "5000.00",
                  "currency": "MXN",
                  "items": [
                    {
                      "zoneId": 31,
                      "zoneName": "VIP",
                      "seatId": 9002,
                      "rowLabel": "A",
                      "seatNumber": 2,
                      "quantity": 1,
                      "unitPrice": "2500.00"
                    }
                  ]
                }
                """;
        Reservation r = InventoryService.parseReservation(client.getMapper().readTree(json));
        assertEquals(5001L, r.getId());
        assertEquals(600, r.getSecondsRemaining());
        assertEquals(new BigDecimal("5000.00"), r.getTotal());
        assertEquals(1, r.getItems().size());
        assertEquals("VIP · Asiento A2", r.getItems().get(0).getDisplayLabel());
    }

    @Test
    void parsesEventSalesWithZoneAndDayMetrics() throws Exception {
        String json = """
                {
                  "eventId": 12,
                  "currency": "MXN",
                  "purchases": 210,
                  "ticketsSold": 520,
                  "grossRevenue": "608800.00",
                  "capacity": 2100,
                  "occupancyRate": 0.2476,
                  "byZone": [
                    {
                      "zoneId": 31,
                      "name": "VIP",
                      "price": "2500.00",
                      "capacity": 100,
                      "sold": 88,
                      "reserved": 4,
                      "revenue": "220000.00"
                    }
                  ],
                  "byDay": [
                    {
                      "date": "2026-10-25",
                      "purchases": 120,
                      "revenue": "350000.00"
                    }
                  ]
                }
                """;
        EventSales es = PurchaseService.parseEventSales(client.getMapper().readTree(json));
        assertEquals(new BigDecimal("608800.00"), es.getGrossRevenue());
        assertEquals(0.2476, es.getOccupancyRate(), 0.0001);
        assertEquals(1, es.getByZone().size());
        assertEquals(LocalDate.of(2026, 10, 25), es.getByDay().get(0).getDate());
    }

    @Test
    void parsesAdminSummaryToleratingUnavailableSections() throws Exception {
        String json = """
                {
                  "generatedAt": "2026-10-26T15:30:00Z",
                  "events": {
                    "total": 6,
                    "byStatus": { "DRAFT": 1, "PUBLISHED": 5, "CANCELLED": 0 },
                    "upcoming": 5
                  },
                  "venues": { "total": 4 },
                  "users": null,
                  "sales": null,
                  "unavailableSections": ["users", "sales"]
                }
                """;
        AdminSummary summary = CatalogService.parseAdminSummary(client.getMapper().readTree(json));
        assertEquals(6, summary.getEventsTotal());
        assertEquals(4, summary.getVenuesTotal());
        assertNull(summary.getUsersTotal());
        assertNull(summary.getSalesGrossRevenue());
        assertTrue(summary.getUnavailableSections().contains("users"));
        assertTrue(summary.getUnavailableSections().contains("sales"));
        assertNotNull(summary.getGeneratedAt());
    }

    @Test
    void parsesPurchaseWithNullPaymentReferenceSafely() throws Exception {
        String json = """
                {
                  "id": 8001,
                  "reservationId": 5001,
                  "userId": 101,
                  "eventId": 12,
                  "total": "900.00",
                  "currency": "MXN",
                  "paymentProvider": "stripe",
                  "paymentReference": null,
                  "status": "DECLINED",
                  "failedAttempts": 1,
                  "createdAt": "2026-10-26T15:45:10Z"
                }
                """;
        Purchase p = PurchaseService.parsePurchase(client.getMapper().readTree(json));
        assertEquals("", p.getPaymentReference());
        assertEquals("DECLINED", p.getStatus());
    }

    @Test
    void parsesGeneralAndUsedTicketsCorrectly() throws Exception {
        String json = """
                {
                  "id": "3f1c9a6e-6b2d-4c8e-9a51-2f0d7c1e4b10",
                  "purchaseId": 8001,
                  "status": "USED",
                  "usedAt": "2026-12-05T01:32:08Z",
                  "qrImageUrl": "http://localhost:8080/api/v1/tickets/3f1c9a6e-6b2d-4c8e-9a51-2f0d7c1e4b10/qr",
                  "signedToken": "header.payload.sig",
                  "event": {
                    "id": 12,
                    "title": "Noche de Rock Nacional",
                    "startsAt": "2026-12-05T02:00:00Z",
                    "venueName": "Auditorio Telmex",
                    "city": "Zapopan",
                    "status": "PUBLISHED"
                  },
                  "zone": {
                    "id": 32,
                    "name": "General",
                    "type": "GENERAL"
                  },
                  "seat": null,
                  "issuedAt": "2026-10-26T15:45:12Z"
                }
                """;
        Ticket t = TicketService.parseTicket(client.getMapper().readTree(json));
        assertEquals("USED", t.getStatus());
        assertNotNull(t.getUsedAt());
        assertEquals("General", t.getSeatDisplay());
    }

    @Test
    void validatesPasswordUtf8ByteLimit() {
        assertTrue(AuthService.isPasswordWithinByteLimit("Segura!2026"));
        assertFalse(AuthService.isPasswordWithinByteLimit("1234567"));
        // 37 'ñ' characters = 74 UTF-8 bytes (> 72 bytes limit for bcrypt)
        assertFalse(AuthService.isPasswordWithinByteLimit("ñ".repeat(37)));
        assertTrue(AuthService.isPasswordWithinByteLimit("ñ".repeat(36)));
    }

    @Test
    void parsesBackendCheckoutSessionAndFinancialBreakdown() throws Exception {
        String json = """
                {
                  "purchaseId": 9001,
                  "reservationId": 45,
                  "checkoutSessionId": "cs_test_server_123",
                  "checkoutUrl": "https://checkout.stripe.com/c/pay/cs_test_server_123",
                  "expiresAt": "2026-12-07T08:30:00Z",
                  "subtotal": "1000.00",
                  "serviceFee": "100.00",
                  "taxAmount": "176.00",
                  "total": "1276.00",
                  "currency": "MXN"
                }
                """;
        CheckoutSessionResponse res = PurchaseService.parseCheckoutSession(client.getMapper().readTree(json));
        assertEquals(9001L, res.getPurchaseId());
        assertEquals("cs_test_server_123", res.getCheckoutSessionId());
        assertEquals("https://checkout.stripe.com/c/pay/cs_test_server_123", res.getCheckoutUrl());
        assertEquals(new BigDecimal("1000.00"), res.getSubtotal());
        assertEquals(new BigDecimal("100.00"), res.getServiceFee());
        assertEquals(new BigDecimal("176.00"), res.getTaxAmount());
        assertEquals(new BigDecimal("1276.00"), res.getTotal());
    }

    @Test
    void parsesTicketAccessGate() throws Exception {
        String json = """
                {
                  "id": "3f1c9a6e-6b2d-4c8e-9a51-2f0d7c1e4b10",
                  "purchaseId": 8001,
                  "status": "VALID",
                  "accessGate": "Puerta Norte B",
                  "qrImageUrl": "http://localhost:8080/api/v1/tickets/3f1c9a6e-6b2d-4c8e-9a51-2f0d7c1e4b10/qr",
                  "signedToken": "header.payload.sig",
                  "event": {
                    "id": 12,
                    "title": "Noche de Rock Nacional",
                    "startsAt": "2026-12-05T02:00:00Z",
                    "venueName": "Auditorio Telmex",
                    "city": "Zapopan",
                    "status": "PUBLISHED"
                  },
                  "zone": {
                    "id": 32,
                    "name": "VIP",
                    "type": "NUMBERED"
                  },
                  "issuedAt": "2026-10-26T15:45:12Z"
                }
                """;
        Ticket t = TicketService.parseTicket(client.getMapper().readTree(json));
        assertEquals("Puerta Norte B", t.getAccessGate());
    }
}
