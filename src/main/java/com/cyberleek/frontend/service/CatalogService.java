package com.cyberleek.frontend.service;

import com.cyberleek.frontend.model.AdminSummary;
import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.PageResult;
import com.cyberleek.frontend.model.Venue;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.scene.image.Image;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CatalogService {
    private final ApiClient api;

    public CatalogService() {
        this(ApiClient.getInstance());
    }

    public CatalogService(ApiClient api) {
        this.api = api;
    }

    public static class EventStaffAssignment {
        public final long eventId;
        public final long userId;
        public final String assignedGate;
        public final String shiftNotes;
        public final Instant assignedAt;

        public EventStaffAssignment(long eventId, long userId, Instant assignedAt) {
            this(eventId, userId, null, null, assignedAt);
        }

        public EventStaffAssignment(long eventId, long userId, String assignedGate, String shiftNotes, Instant assignedAt) {
            this.eventId = eventId;
            this.userId = userId;
            this.assignedGate = assignedGate;
            this.shiftNotes = shiftNotes;
            this.assignedAt = assignedAt;
        }
    }

    public PageResult<Event> listPublicEvents(String q, String category, String city, Long venueId,
                                              Instant from, Instant to, int page, int pageSize) throws Exception {
        StringBuilder qs = new StringBuilder("?page=" + page + "&pageSize=" + pageSize);
        if (q != null && !q.isBlank()) qs.append("&q=").append(URLEncoder.encode(q.trim(), StandardCharsets.UTF_8));
        if (category != null && !category.isBlank()) qs.append("&category=").append(category);
        if (city != null && !city.isBlank()) qs.append("&city=").append(URLEncoder.encode(city.trim(), StandardCharsets.UTF_8));
        if (venueId != null) qs.append("&venueId=").append(venueId);
        if (from != null) qs.append("&from=").append(from);
        if (to != null) qs.append("&to=").append(to);

        JsonNode root = api.call(api.request("GET", "/events" + qs, null), 200);
        return parseEventPage(root);
    }

    public Event getEvent(long eventId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/events/" + eventId, null), 200);
        return api.getMapper().treeToValue(root, Event.class);
    }

    public PageResult<Event> listOrganizerEvents(String status, int page, int pageSize) throws Exception {
        StringBuilder qs = new StringBuilder("?page=" + page + "&pageSize=" + pageSize);
        if (status != null && !status.isBlank()) qs.append("&status=").append(status);
        JsonNode root = api.call(api.request("GET", "/organizer/events" + qs, null), 200);
        return parseEventPage(root);
    }

    public Event createEvent(long venueId, String title, String description, String category, Instant startsAt) throws Exception {
        return createEvent(venueId, title, description, category, startsAt, null, null, "ALL_AGES", null, null);
    }

    public Event createEvent(long venueId, String title, String description, String category, Instant startsAt,
                             Instant doorsOpenAt, Instant endsAt, String ageRestriction,
                             String lineup, String accessPolicy) throws Exception {
        Map<String, Object> body = buildEventPayload(venueId, title, description, category, startsAt,
                doorsOpenAt, endsAt, ageRestriction, lineup, accessPolicy);
        JsonNode root = api.call(api.request("POST", "/events", body), 201);
        return api.getMapper().treeToValue(root, Event.class);
    }

    public Event updateEvent(long eventId, long venueId, String title, String description, String category, Instant startsAt) throws Exception {
        return updateEvent(eventId, venueId, title, description, category, startsAt, null, null, "ALL_AGES", null, null);
    }

    public Event updateEvent(long eventId, long venueId, String title, String description, String category, Instant startsAt,
                             Instant doorsOpenAt, Instant endsAt, String ageRestriction,
                             String lineup, String accessPolicy) throws Exception {
        Map<String, Object> body = buildEventPayload(venueId, title, description, category, startsAt,
                doorsOpenAt, endsAt, ageRestriction, lineup, accessPolicy);
        JsonNode root = api.call(api.request("PUT", "/events/" + eventId, body), 200);
        return api.getMapper().treeToValue(root, Event.class);
    }

    private static Map<String, Object> buildEventPayload(long venueId, String title, String description,
                                                         String category, Instant startsAt, Instant doorsOpenAt,
                                                         Instant endsAt, String ageRestriction,
                                                         String lineup, String accessPolicy) {
        Map<String, Object> body = new HashMap<>();
        body.put("venueId", venueId);
        body.put("title", title);
        body.put("description", description);
        body.put("category", category);
        body.put("startsAt", startsAt.toString());
        if (doorsOpenAt != null) body.put("doorsOpenAt", doorsOpenAt.toString());
        if (endsAt != null) body.put("endsAt", endsAt.toString());
        if (ageRestriction != null && !ageRestriction.isBlank()) body.put("ageRestriction", ageRestriction);
        if (lineup != null && !lineup.isBlank()) body.put("lineup", lineup.trim());
        if (accessPolicy != null && !accessPolicy.isBlank()) body.put("accessPolicy", accessPolicy.trim());
        return body;
    }

    public void deleteEvent(long eventId) throws Exception {
        api.call(api.request("DELETE", "/events/" + eventId, null), 204);
    }

    public Event changeEventStatus(long eventId, String status) throws Exception {
        JsonNode root = api.call(api.request("PATCH", "/events/" + eventId + "/status",
                Map.of("status", status)), 200);
        return api.getMapper().treeToValue(root, Event.class);
    }

    public void uploadPoster(long eventId, Path filePath, String mimeType) throws Exception {
        api.uploadMultipartFile("/events/" + eventId + "/poster", "file", filePath, mimeType);
    }

    public Image downloadPoster(String posterUrlOrPath) throws Exception {
        byte[] bytes = api.downloadBytes(posterUrlOrPath);
        return new Image(new ByteArrayInputStream(bytes));
    }

    public PageResult<Venue> listVenues(String city, String q, int page, int pageSize) throws Exception {
        StringBuilder qs = new StringBuilder("?page=" + page + "&pageSize=" + pageSize);
        if (city != null && !city.isBlank()) qs.append("&city=").append(URLEncoder.encode(city.trim(), StandardCharsets.UTF_8));
        if (q != null && !q.isBlank()) qs.append("&q=").append(URLEncoder.encode(q.trim(), StandardCharsets.UTF_8));

        JsonNode root = api.call(api.request("GET", "/venues" + qs, null), 200);
        List<Venue> items = new ArrayList<>();
        for (JsonNode n : root.path("items")) {
            items.add(api.getMapper().treeToValue(n, Venue.class));
        }
        return new PageResult<>(
                items,
                root.path("page").asInt(1),
                root.path("pageSize").asInt(20),
                root.path("totalItems").asInt(items.size()),
                root.path("totalPages").asInt(1)
        );
    }

    public Venue createVenue(String name, String address, String city) throws Exception {
        return createVenue(name, address, city, null, null, null, null, null, null);
    }

    public Venue createVenue(String name, String address, String city,
                             String state, String country, String postalCode,
                             Integer maxCapacity, String contactPhone, String accessNotes) throws Exception {
        Map<String, Object> body = buildVenuePayload(name, address, city, state, country, postalCode,
                maxCapacity, contactPhone, accessNotes);
        JsonNode root = api.call(api.request("POST", "/venues", body), 201);
        return api.getMapper().treeToValue(root, Venue.class);
    }

    public Venue updateVenue(long venueId, String name, String address, String city) throws Exception {
        return updateVenue(venueId, name, address, city, null, null, null, null, null, null);
    }

    public Venue updateVenue(long venueId, String name, String address, String city,
                             String state, String country, String postalCode,
                             Integer maxCapacity, String contactPhone, String accessNotes) throws Exception {
        Map<String, Object> body = buildVenuePayload(name, address, city, state, country, postalCode,
                maxCapacity, contactPhone, accessNotes);
        JsonNode root = api.call(api.request("PUT", "/venues/" + venueId, body), 200);
        return api.getMapper().treeToValue(root, Venue.class);
    }

    private static Map<String, Object> buildVenuePayload(String name, String address, String city,
                                                         String state, String country, String postalCode,
                                                         Integer maxCapacity, String contactPhone, String accessNotes) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("address", address);
        body.put("city", city);
        if (state != null && !state.isBlank()) body.put("state", state.trim());
        if (country != null && !country.isBlank()) body.put("country", country.trim());
        if (postalCode != null && !postalCode.isBlank()) body.put("postalCode", postalCode.trim());
        if (maxCapacity != null) body.put("maxCapacity", maxCapacity);
        if (contactPhone != null && !contactPhone.isBlank()) body.put("contactPhone", contactPhone.trim());
        if (accessNotes != null && !accessNotes.isBlank()) body.put("accessNotes", accessNotes.trim());
        return body;
    }

    public void deleteVenue(long venueId) throws Exception {
        api.call(api.request("DELETE", "/venues/" + venueId, null), 204);
    }

    public List<EventStaffAssignment> listEventStaff(long eventId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/events/" + eventId + "/staff", null), 200);
        List<EventStaffAssignment> list = new ArrayList<>();
        for (JsonNode n : root) {
            Instant assignedAt = n.hasNonNull("assignedAt") ? Instant.parse(n.get("assignedAt").asText()) : null;
            String assignedGate = n.hasNonNull("assignedGate") ? n.get("assignedGate").asText() : null;
            String shiftNotes = n.hasNonNull("shiftNotes") ? n.get("shiftNotes").asText() : null;
            list.add(new EventStaffAssignment(
                    n.get("eventId").asLong(),
                    n.get("userId").asLong(),
                    assignedGate,
                    shiftNotes,
                    assignedAt
            ));
        }
        return list;
    }

    public void assignEventStaff(long eventId, long userId) throws Exception {
        assignEventStaff(eventId, userId, null, null);
    }

    public void assignEventStaff(long eventId, long userId, String assignedGate, String shiftNotes) throws Exception {
        Map<String, Object> body = new HashMap<>();
        if (assignedGate != null && !assignedGate.isBlank()) body.put("assignedGate", assignedGate.trim());
        if (shiftNotes != null && !shiftNotes.isBlank()) body.put("shiftNotes", shiftNotes.trim());
        api.call(api.request("PUT", "/events/" + eventId + "/staff/" + userId, body.isEmpty() ? null : body), 200);
    }

    public void unassignEventStaff(long eventId, long userId) throws Exception {
        api.call(api.request("DELETE", "/events/" + eventId + "/staff/" + userId, null), 204);
    }

    public AdminSummary getAdminSummary() throws Exception {
        JsonNode root = api.call(api.request("GET", "/admin/summary", null), 200);
        return parseAdminSummary(root);
    }

    public static AdminSummary parseAdminSummary(JsonNode root) {
        AdminSummary s = new AdminSummary();
        if (root.hasNonNull("generatedAt")) {
            s.setGeneratedAt(Instant.parse(root.get("generatedAt").asText()));
        }
        Set<String> missing = new HashSet<>();
        for (JsonNode m : root.path("unavailableSections")) {
            missing.add(m.asText());
        }
        s.setUnavailableSections(missing);

        JsonNode ev = root.path("events");
        s.setEventsTotal(ev.path("total").asInt(0));
        s.setEventsUpcoming(ev.path("upcoming").asInt(0));
        Map<String, Integer> byStatus = new HashMap<>();
        ev.path("byStatus").fields().forEachRemaining(e -> byStatus.put(e.getKey(), e.getValue().asInt(0)));
        s.setEventsByStatus(byStatus);

        s.setVenuesTotal(root.path("venues").path("total").asInt(0));

        JsonNode users = root.get("users");
        if (users != null && !users.isNull() && !missing.contains("users")) {
            s.setUsersTotal(users.path("total").asInt(0));
            s.setUsersSuspended(users.path("suspended").asInt(0));
            Map<String, Integer> byRole = new HashMap<>();
            users.path("byRole").fields().forEachRemaining(e -> byRole.put(e.getKey(), e.getValue().asInt(0)));
            s.setUsersByRole(byRole);
        }

        JsonNode sales = root.get("sales");
        if (sales != null && !sales.isNull() && !missing.contains("sales")) {
            s.setSalesPurchases(sales.path("purchases").asInt(0));
            s.setSalesGrossRevenue(new BigDecimal(sales.path("grossRevenue").asText("0.00")));
            s.setSalesCurrency(sales.path("currency").asText("MXN"));
        }
        return s;
    }

    private PageResult<Event> parseEventPage(JsonNode root) throws Exception {
        List<Event> items = new ArrayList<>();
        for (JsonNode n : root.path("items")) {
            items.add(api.getMapper().treeToValue(n, Event.class));
        }
        return new PageResult<>(
                items,
                root.path("page").asInt(1),
                root.path("pageSize").asInt(20),
                root.path("totalItems").asInt(items.size()),
                root.path("totalPages").asInt(1)
        );
    }
}
