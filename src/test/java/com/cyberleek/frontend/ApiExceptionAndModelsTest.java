package com.cyberleek.frontend;

import com.cyberleek.frontend.model.AdminSummary;
import com.cyberleek.frontend.model.EventSales;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.service.ApiClient;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.service.InventoryService;
import com.cyberleek.frontend.service.PurchaseService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
