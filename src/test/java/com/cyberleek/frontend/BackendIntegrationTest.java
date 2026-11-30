package com.cyberleek.frontend;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.PageResult;
import com.cyberleek.frontend.model.Purchase;
import com.cyberleek.frontend.model.PurchaseResult;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.SeatMap;
import com.cyberleek.frontend.model.User;
import com.cyberleek.frontend.model.ZoneAvailability;
import com.cyberleek.frontend.service.ApiClient;
import com.cyberleek.frontend.service.AuthService;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.service.InventoryService;
import com.cyberleek.frontend.service.PurchaseService;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackendIntegrationTest {

    @Test
    void fullBuyerFlowAgainstLiveGatewayWhenAvailable() throws Exception {
        ApiClient api = new ApiClient("http://localhost:8080/api/v1");
        AuthService auth = new AuthService(api);

        boolean backendUp = false;
        try {
            AuthService.HealthStatus health = auth.getHealth();
            backendUp = "UP".equals(health.services.get("identity"))
                    && "UP".equals(health.services.get("catalog"))
                    && "UP".equals(health.services.get("inventory"))
                    && "UP".equals(health.services.get("purchase"));
        } catch (Exception ignored) {
        }
        Assumptions.assumeTrue(backendUp, "Backend TicketHub-API no está activo en localhost:8080; prueba omitida.");

        User buyer = auth.login("comprador@tickethub.local", "Buyer1234!", false);
        assertEquals("BUYER", buyer.getRole());

        CatalogService catalog = new CatalogService(api);
        PageResult<Event> events = catalog.listPublicEvents(null, null, null, null, null, null, 1, 20);
        assertFalse(events.getItems().isEmpty(), "Debe haber eventos precargados en catálogo");

        Event target = events.getItems().get(0);
        InventoryService inventory = new InventoryService(api);
        InventoryService.EventAvailability avail = inventory.getEventAvailability(target.getId());
        assertFalse(avail.zones.isEmpty());

        ZoneAvailability generalZone = avail.zones.stream()
                .filter(z -> !z.isNumbered() && z.getAvailable() > 0)
                .findFirst()
                .orElse(null);

        ZoneAvailability numberedZone = avail.zones.stream()
                .filter(z -> z.isNumbered() && z.getAvailable() > 0)
                .findFirst()
                .orElse(null);

        if (numberedZone != null) {
            SeatMap map = inventory.getZoneSeatMap(numberedZone.getId());
            assertFalse(map.getRows().isEmpty());
        }

        Assumptions.assumeTrue(generalZone != null, "Se requiere al menos una zona GENERAL disponible para la prueba de compra");

        try {
            Reservation existing = inventory.getActiveReservation();
            inventory.cancelReservation(existing.getId());
        } catch (Exception ignored) {
        }

        Reservation reservation = inventory.createReservation(
                target.getId(),
                List.of(),
                Map.of(generalZone.getId(), 1)
        );
        assertEquals("ACTIVE", reservation.getStatus());
        assertTrue(reservation.getSecondsRemaining() > 0);

        PurchaseService purchaseService = new PurchaseService(api);
        PurchaseResult purchaseResult = purchaseService.pay(reservation.getId(), "pm_card_visa");
        assertNotNull(purchaseResult.getPurchase());
        assertEquals("PAID", purchaseResult.getPurchase().getStatus());

        PageResult<Purchase> myPurchases = purchaseService.listMyPurchases(1, 20);
        assertTrue(myPurchases.getItems().stream()
                .anyMatch(p -> p.getId() == purchaseResult.getPurchase().getId()));
    }
}
