package com.cyberleek.frontend.service;

import com.cyberleek.frontend.model.CheckoutSessionResponse;
import com.cyberleek.frontend.model.EventSales;
import com.cyberleek.frontend.model.PageResult;
import com.cyberleek.frontend.model.Purchase;
import com.cyberleek.frontend.model.PurchaseResult;
import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class PurchaseService {
    private final ApiClient api;

    public PurchaseService() {
        this(ApiClient.getInstance());
    }

    public PurchaseService(ApiClient api) {
        this.api = api;
    }

    public static class VerifySessionResult {
        private final boolean pending;
        private final PurchaseResult purchaseResult;

        private VerifySessionResult(boolean pending, PurchaseResult purchaseResult) {
            this.pending = pending;
            this.purchaseResult = purchaseResult;
        }

        public static VerifySessionResult pending() {
            return new VerifySessionResult(true, null);
        }

        public static VerifySessionResult confirmed(PurchaseResult result) {
            return new VerifySessionResult(false, result);
        }

        public boolean isPending() { return pending; }
        public PurchaseResult getPurchaseResult() { return purchaseResult; }
    }

    public CheckoutSessionResponse createCheckoutSession(long reservationId) throws Exception {
        JsonNode root = api.call(api.request("POST", "/purchases/checkout-session",
                Map.of("reservationId", reservationId)), 201);
        return parseCheckoutSession(root);
    }

    public VerifySessionResult verifyCheckoutSession(String sessionId) throws Exception {
        JsonNode root = api.call(api.request("POST", "/purchases/checkout-session/" + sessionId + "/verify",
                Map.of()), 200);
        if ("CHECKOUT_PENDING".equalsIgnoreCase(root.path("status").asText(""))) {
            return VerifySessionResult.pending();
        }
        return VerifySessionResult.confirmed(parsePurchaseResult(root));
    }

    public PurchaseResult pay(long reservationId, String paymentMethodToken) throws Exception {
        JsonNode root = api.call(api.request("POST", "/purchases",
                Map.of("reservationId", reservationId, "paymentMethodToken", paymentMethodToken)), 201);
        return parsePurchaseResult(root);
    }

    private static PurchaseResult parsePurchaseResult(JsonNode root) {
        PurchaseResult result = new PurchaseResult();
        result.setPurchase(parsePurchase(root.get("purchase")));
        result.setTicketIssuance(root.path("ticketIssuance").asText("PENDING"));
        List<String> ids = new ArrayList<>();
        for (JsonNode id : root.path("ticketIds")) {
            ids.add(id.asText());
        }
        result.setTicketIds(ids);
        return result;
    }

    public static CheckoutSessionResponse parseCheckoutSession(JsonNode root) {
        CheckoutSessionResponse res = new CheckoutSessionResponse();
        res.setPurchaseId(root.path("purchaseId").asLong());
        res.setReservationId(root.path("reservationId").asLong());
        res.setCheckoutSessionId(root.path("checkoutSessionId").asText(""));
        res.setCheckoutUrl(root.path("checkoutUrl").asText(""));
        if (root.hasNonNull("expiresAt")) {
            res.setExpiresAt(Instant.parse(root.get("expiresAt").asText()));
        }
        res.setTotal(new BigDecimal(root.path("total").asText("0.00")));
        if (root.hasNonNull("subtotal")) {
            res.setSubtotal(new BigDecimal(root.get("subtotal").asText("0.00")));
        }
        if (root.hasNonNull("serviceFee")) {
            res.setServiceFee(new BigDecimal(root.get("serviceFee").asText("0.00")));
        }
        if (root.hasNonNull("taxAmount")) {
            res.setTaxAmount(new BigDecimal(root.get("taxAmount").asText("0.00")));
        }
        res.setCurrency(root.path("currency").asText("MXN"));
        return res;
    }

    public PageResult<Purchase> listMyPurchases(int page, int pageSize) throws Exception {
        JsonNode root = api.call(api.request("GET", "/purchases/me?page=" + page + "&pageSize=" + pageSize, null), 200);
        List<Purchase> items = new ArrayList<>();
        for (JsonNode n : root.path("items")) {
            items.add(parsePurchase(n));
        }
        return new PageResult<>(
                items,
                root.path("page").asInt(1),
                root.path("pageSize").asInt(20),
                root.path("totalItems").asInt(items.size()),
                root.path("totalPages").asInt(1)
        );
    }

    public Purchase getPurchase(long purchaseId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/purchases/" + purchaseId, null), 200);
        return parsePurchase(root);
    }

    public EventSales getEventSales(long eventId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/events/" + eventId + "/sales", null), 200);
        return parseEventSales(root);
    }

    public static Purchase parsePurchase(JsonNode n) {
        Purchase p = new Purchase();
        p.setId(n.get("id").asLong());
        p.setReservationId(n.get("reservationId").asLong());
        p.setUserId(n.get("userId").asLong());
        p.setEventId(n.get("eventId").asLong());
        p.setTotal(new BigDecimal(n.get("total").asText("0.00")));
        if (n.hasNonNull("subtotal")) {
            p.setSubtotal(new BigDecimal(n.get("subtotal").asText("0.00")));
        }
        if (n.hasNonNull("serviceFee")) {
            p.setServiceFee(new BigDecimal(n.get("serviceFee").asText("0.00")));
        }
        if (n.hasNonNull("taxAmount")) {
            p.setTaxAmount(new BigDecimal(n.get("taxAmount").asText("0.00")));
        }
        p.setCurrency(n.path("currency").asText("MXN"));
        p.setPaymentProvider(n.path("paymentProvider").asText("stripe"));
        p.setPaymentReference(n.hasNonNull("paymentReference") ? n.get("paymentReference").asText() : "");
        p.setStatus(n.get("status").asText());
        p.setFailedAttempts(n.path("failedAttempts").asInt(0));
        if (n.hasNonNull("createdAt")) {
            p.setCreatedAt(Instant.parse(n.get("createdAt").asText()));
        }
        return p;
    }

    public static EventSales parseEventSales(JsonNode root) {
        EventSales es = new EventSales();
        es.setEventId(root.get("eventId").asLong());
        es.setCurrency(root.path("currency").asText("MXN"));
        es.setPurchases(root.path("purchases").asInt(0));
        es.setTicketsSold(root.path("ticketsSold").asInt(0));
        es.setGrossRevenue(new BigDecimal(root.path("grossRevenue").asText("0.00")));
        es.setCapacity(root.path("capacity").asInt(0));
        es.setOccupancyRate(root.path("occupancyRate").asDouble(0.0));

        List<EventSales.ZoneSales> zones = new ArrayList<>();
        for (JsonNode z : root.path("byZone")) {
            EventSales.ZoneSales zs = new EventSales.ZoneSales();
            zs.setZoneId(z.get("zoneId").asLong());
            zs.setName(z.get("name").asText());
            zs.setPrice(new BigDecimal(z.get("price").asText("0.00")));
            zs.setCapacity(z.get("capacity").asInt());
            zs.setSold(z.get("sold").asInt());
            zs.setReserved(z.get("reserved").asInt());
            zs.setRevenue(new BigDecimal(z.get("revenue").asText("0.00")));
            zones.add(zs);
        }
        es.setByZone(zones);

        List<EventSales.DaySales> days = new ArrayList<>();
        for (JsonNode d : root.path("byDay")) {
            EventSales.DaySales ds = new EventSales.DaySales();
            ds.setDate(LocalDate.parse(d.get("date").asText()));
            ds.setPurchases(d.get("purchases").asInt());
            ds.setRevenue(new BigDecimal(d.get("revenue").asText("0.00")));
            days.add(ds);
        }
        es.setByDay(days);
        return es;
    }
}
