package com.cyberleek.frontend.service;

import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.ReservationItem;
import com.cyberleek.frontend.model.Seat;
import com.cyberleek.frontend.model.SeatMap;
import com.cyberleek.frontend.model.SeatRow;
import com.cyberleek.frontend.model.ZoneAvailability;
import com.cyberleek.frontend.model.ZoneDetail;
import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class InventoryService {
    private final ApiClient api;

    public InventoryService() {
        this(ApiClient.getInstance());
    }

    public InventoryService(ApiClient api) {
        this.api = api;
    }

    public static class EventAvailability {
        public final long eventId;
        public final boolean soldOut;
        public final List<ZoneAvailability> zones;

        public EventAvailability(long eventId, boolean soldOut, List<ZoneAvailability> zones) {
            this.eventId = eventId;
            this.soldOut = soldOut;
            this.zones = zones;
        }
    }

    public static class SeatRowInput {
        public final String rowLabel;
        public final int seatCount;

        public SeatRowInput(String rowLabel, int seatCount) {
            this.rowLabel = rowLabel;
            this.seatCount = seatCount;
        }
    }

    public EventAvailability getEventAvailability(long eventId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/events/" + eventId + "/availability", null), 200);
        List<ZoneAvailability> zones = new ArrayList<>();
        for (JsonNode z : root.path("zones")) {
            ZoneAvailability za = new ZoneAvailability();
            za.setId(z.get("id").asLong());
            za.setName(z.get("name").asText());
            za.setType(z.get("type").asText());
            za.setPrice(new BigDecimal(z.get("price").asText("0.00")));
            za.setCurrency(z.path("currency").asText("MXN"));
            za.setCapacity(z.get("capacity").asInt());
            za.setAvailable(z.get("available").asInt());
            za.setSoldOut(z.get("soldOut").asBoolean());
            zones.add(za);
        }
        return new EventAvailability(root.get("eventId").asLong(), root.get("soldOut").asBoolean(), zones);
    }

    public SeatMap getZoneSeatMap(long zoneId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/zones/" + zoneId + "/seats", null), 200);
        SeatMap map = new SeatMap();
        map.setZoneId(root.get("zoneId").asLong());
        map.setEventId(root.get("eventId").asLong());
        map.setName(root.get("name").asText());
        map.setPrice(new BigDecimal(root.get("price").asText("0.00")));
        map.setCurrency(root.path("currency").asText("MXN"));

        List<SeatRow> rows = new ArrayList<>();
        for (JsonNode r : root.path("rows")) {
            SeatRow sr = new SeatRow();
            sr.setRowLabel(r.get("rowLabel").asText());
            List<Seat> seats = new ArrayList<>();
            for (JsonNode s : r.path("seats")) {
                Seat seat = new Seat();
                seat.setId(s.get("id").asLong());
                seat.setSeatNumber(s.get("seatNumber").asInt());
                seat.setStatus(s.get("status").asText());
                seats.add(seat);
            }
            sr.setSeats(seats);
            rows.add(sr);
        }
        map.setRows(rows);
        return map;
    }

    public List<ZoneDetail> listEventZones(long eventId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/events/" + eventId + "/zones", null), 200);
        List<ZoneDetail> list = new ArrayList<>();
        for (JsonNode z : root) {
            list.add(parseZoneDetail(z));
        }
        return list;
    }

    public ZoneDetail createZone(long eventId, String name, String type, BigDecimal price, int capacity) throws Exception {
        Map<String, Object> body = Map.of(
                "name", name,
                "type", type,
                "price", price.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                "capacity", capacity
        );
        JsonNode root = api.call(api.request("POST", "/events/" + eventId + "/zones", body), 201);
        return parseZoneDetail(root);
    }

    public ZoneDetail updateZone(long zoneId, String name, String type, BigDecimal price, int capacity) throws Exception {
        Map<String, Object> body = Map.of(
                "name", name,
                "type", type,
                "price", price.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                "capacity", capacity
        );
        JsonNode root = api.call(api.request("PUT", "/zones/" + zoneId, body), 200);
        return parseZoneDetail(root);
    }

    public void deleteZone(long zoneId) throws Exception {
        api.call(api.request("DELETE", "/zones/" + zoneId, null), 204);
    }

    public void generateZoneSeats(long zoneId, List<SeatRowInput> rows) throws Exception {
        List<Map<String, Object>> rowPayloads = new ArrayList<>();
        for (SeatRowInput r : rows) {
            rowPayloads.add(Map.of("rowLabel", r.rowLabel, "seatCount", r.seatCount));
        }
        api.call(api.request("POST", "/zones/" + zoneId + "/seats", Map.of("rows", rowPayloads)), 201);
    }

    public Reservation createReservation(long eventId, List<Long> seatIds, Map<Long, Integer> generalQuantities) throws Exception {
        List<Map<String, Object>> items = new ArrayList<>();
        if (seatIds != null) {
            for (Long sid : seatIds) {
                items.add(Map.of("seatId", sid));
            }
        }
        if (generalQuantities != null) {
            for (Map.Entry<Long, Integer> entry : generalQuantities.entrySet()) {
                if (entry.getValue() != null && entry.getValue() > 0) {
                    items.add(Map.of("zoneId", entry.getKey(), "quantity", entry.getValue()));
                }
            }
        }
        JsonNode root = api.call(api.request("POST", "/reservations",
                Map.of("eventId", eventId, "items", items)), 201);
        return parseReservation(root);
    }

    public Reservation getActiveReservation() throws Exception {
        JsonNode root = api.call(api.request("GET", "/reservations/active", null), 200);
        return parseReservation(root);
    }

    public Reservation getReservation(long reservationId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/reservations/" + reservationId, null), 200);
        return parseReservation(root);
    }

    public Reservation cancelReservation(long reservationId) throws Exception {
        JsonNode root = api.call(api.request("POST", "/reservations/" + reservationId + "/cancel", null), 200);
        return parseReservation(root);
    }

    private ZoneDetail parseZoneDetail(JsonNode z) {
        ZoneDetail zd = new ZoneDetail();
        zd.setId(z.get("id").asLong());
        zd.setEventId(z.path("eventId").asLong());
        zd.setName(z.get("name").asText());
        zd.setType(z.get("type").asText());
        zd.setPrice(new BigDecimal(z.get("price").asText("0.00")));
        zd.setCurrency(z.path("currency").asText("MXN"));
        zd.setCapacity(z.get("capacity").asInt());
        zd.setReservedCount(z.path("reservedCount").asInt(0));
        zd.setSoldCount(z.path("soldCount").asInt(0));
        return zd;
    }

    public static Reservation parseReservation(JsonNode root) {
        Reservation r = new Reservation();
        r.setId(root.get("id").asLong());
        r.setUserId(root.get("userId").asLong());
        r.setEventId(root.get("eventId").asLong());
        r.setStatus(root.get("status").asText());
        if (root.hasNonNull("createdAt")) r.setCreatedAt(Instant.parse(root.get("createdAt").asText()));
        if (root.hasNonNull("expiresAt")) r.setExpiresAt(Instant.parse(root.get("expiresAt").asText()));
        r.setSecondsRemaining(root.path("secondsRemaining").asInt(0));
        r.setTotal(new BigDecimal(root.get("total").asText("0.00")));
        r.setCurrency(root.path("currency").asText("MXN"));

        List<ReservationItem> items = new ArrayList<>();
        for (JsonNode n : root.path("items")) {
            ReservationItem item = new ReservationItem();
            item.setZoneId(n.get("zoneId").asLong());
            item.setZoneName(n.get("zoneName").asText());
            if (n.hasNonNull("seatId")) item.setSeatId(n.get("seatId").asLong());
            if (n.hasNonNull("rowLabel")) item.setRowLabel(n.get("rowLabel").asText());
            if (n.hasNonNull("seatNumber")) item.setSeatNumber(n.get("seatNumber").asInt());
            item.setQuantity(n.get("quantity").asInt());
            item.setUnitPrice(new BigDecimal(n.get("unitPrice").asText("0.00")));
            items.add(item);
        }
        r.setItems(items);
        return r;
    }
}
