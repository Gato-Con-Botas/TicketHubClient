package com.cyberleek.frontend.service;

import com.cyberleek.frontend.model.PageResult;
import com.cyberleek.frontend.model.Ticket;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.image.Image;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TicketService {
    private final ApiClient api;

    public TicketService() {
        this(ApiClient.getInstance());
    }

    public TicketService(ApiClient api) {
        this.api = api;
    }

    public static class ValidationResult {
        public final String result;
        public final String message;
        public final String ticketId;
        public final long eventId;
        public final String zoneName;
        public final String rowLabel;
        public final Integer seatNumber;
        public final Instant usedAt;

        public ValidationResult(String result, String message, String ticketId, long eventId,
                                String zoneName, String rowLabel, Integer seatNumber, Instant usedAt) {
            this.result = result;
            this.message = message;
            this.ticketId = ticketId;
            this.eventId = eventId;
            this.zoneName = zoneName;
            this.rowLabel = rowLabel;
            this.seatNumber = seatNumber;
            this.usedAt = usedAt;
        }
    }

    public PageResult<Ticket> listMyTickets(String status, Long eventId, int page, int pageSize) throws Exception {
        StringBuilder qs = new StringBuilder("?page=" + page + "&pageSize=" + pageSize);
        if (status != null && !status.isBlank()) qs.append("&status=").append(status);
        if (eventId != null) qs.append("&eventId=").append(eventId);

        JsonNode root = api.call(api.request("GET", "/tickets/me" + qs, null), 200);
        List<Ticket> items = new ArrayList<>();
        for (JsonNode n : root.path("items")) {
            items.add(parseTicket(n));
        }
        return new PageResult<>(
                items,
                root.path("page").asInt(1),
                root.path("pageSize").asInt(20),
                root.path("totalItems").asInt(items.size()),
                root.path("totalPages").asInt(1)
        );
    }

    public Ticket getTicket(String ticketId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/tickets/" + ticketId, null), 200);
        return parseTicket(root);
    }

    public Image downloadTicketQr(String qrImageUrl) throws Exception {
        byte[] bytes = api.downloadBytes(qrImageUrl);
        return new Image(new ByteArrayInputStream(bytes));
    }

    public ValidationResult validateTicket(long eventId, String qrToken) throws Exception {
        JsonNode root = api.call(api.request("POST", "/tickets/validate",
                Map.of("eventId", eventId, "qrToken", qrToken)), 200);
        JsonNode t = root.path("ticket");
        return new ValidationResult(
                root.path("result").asText(),
                root.path("message").asText(),
                t.path("id").asText(""),
                t.path("eventId").asLong(eventId),
                t.path("zoneName").asText(""),
                t.hasNonNull("rowLabel") ? t.get("rowLabel").asText() : null,
                t.hasNonNull("seatNumber") ? t.get("seatNumber").asInt() : null,
                t.hasNonNull("usedAt") ? Instant.parse(t.get("usedAt").asText()) : null
        );
    }

    public static Ticket parseTicket(JsonNode n) {
        Ticket t = new Ticket();
        t.setId(n.get("id").asText());
        t.setPurchaseId(n.get("purchaseId").asLong());
        t.setStatus(n.get("status").asText());
        if (n.hasNonNull("usedAt")) t.setUsedAt(Instant.parse(n.get("usedAt").asText()));
        t.setQrImageUrl(n.path("qrImageUrl").asText(""));
        t.setSignedToken(n.path("signedToken").asText(""));
        if (n.hasNonNull("issuedAt")) t.setIssuedAt(Instant.parse(n.get("issuedAt").asText()));

        JsonNode ev = n.path("event");
        if (ev.isObject()) {
            t.setEventId(ev.path("id").asLong());
            t.setEventTitle(ev.path("title").asText(""));
            if (ev.hasNonNull("startsAt")) t.setEventStartsAt(Instant.parse(ev.get("startsAt").asText()));
            t.setVenueName(ev.path("venueName").asText(""));
            t.setEventCity(ev.path("city").asText(""));
            t.setEventStatus(ev.path("status").asText(""));
        }

        JsonNode zone = n.path("zone");
        if (zone.isObject()) {
            t.setZoneId(zone.path("id").asLong());
            t.setZoneName(zone.path("name").asText(""));
            t.setZoneType(zone.path("type").asText(""));
        }

        JsonNode seat = n.get("seat");
        if (seat != null && seat.isObject()) {
            t.setSeatId(seat.path("id").asLong());
            t.setRowLabel(seat.path("rowLabel").asText());
            t.setSeatNumber(seat.path("seatNumber").asInt());
        }
        return t;
    }
}
