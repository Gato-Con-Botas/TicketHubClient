package com.cyberleek.frontend.service;

import com.cyberleek.frontend.model.PageResult;
import com.cyberleek.frontend.model.Ticket;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.image.Image;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class TicketService {
    private final ApiClient api;

    public TicketService() {
        this(ApiClient.getInstance());
    }

    public TicketService(ApiClient api) {
        this.api = api;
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

    public byte[] downloadTicketQrBytes(String qrImageUrl) throws Exception {
        return api.downloadBytes(qrImageUrl);
    }

    public Image downloadTicketQr(String qrImageUrl) throws Exception {
        byte[] bytes = downloadTicketQrBytes(qrImageUrl);
        return new Image(new ByteArrayInputStream(bytes));
    }

    public static Ticket parseTicket(JsonNode n) {
        Ticket t = new Ticket();
        t.setId(n.get("id").asText());
        t.setPurchaseId(n.get("purchaseId").asLong());
        t.setStatus(n.get("status").asText());
        if (n.hasNonNull("accessGate")) t.setAccessGate(n.get("accessGate").asText());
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
