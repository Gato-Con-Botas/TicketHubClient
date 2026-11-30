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
        public final Instant assignedAt;

        public EventStaffAssignment(long eventId, long userId, Instant assignedAt) {
            this.eventId = eventId;
            this.userId = userId;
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
        Map<String, Object> body = Map.of(
                "venueId", venueId,
                "title", title,
                "description", description,
                "category", category,
                "startsAt", startsAt.toString()
        );
        JsonNode root = api.call(api.request("POST", "/events", body), 201);
        return api.getMapper().treeToValue(root, Event.class);
    }

    public Event updateEvent(long eventId, long venueId, String title, String description, String category, Instant startsAt) throws Exception {
        Map<String, Object> body = Map.of(
                "venueId", venueId,
                "title", title,
                "description", description,
                "category", category,
                "startsAt", startsAt.toString()
        );
        JsonNode root = api.call(api.request("PUT", "/events/" + eventId, body), 200);
        return api.getMapper().treeToValue(root, Event.class);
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
        JsonNode root = api.call(api.request("POST", "/venues",
                Map.of("name", name, "address", address, "city", city)), 201);
        return api.getMapper().treeToValue(root, Venue.class);
    }

    public Venue updateVenue(long venueId, String name, String address, String city) throws Exception {
        JsonNode root = api.call(api.request("PUT", "/venues/" + venueId,
                Map.of("name", name, "address", address, "city", city)), 200);
        return api.getMapper().treeToValue(root, Venue.class);
    }

    public void deleteVenue(long venueId) throws Exception {
        api.call(api.request("DELETE", "/venues/" + venueId, null), 204);
    }

    public List<EventStaffAssignment> listEventStaff(long eventId) throws Exception {
        JsonNode root = api.call(api.request("GET", "/events/" + eventId + "/staff", null), 200);
        List<EventStaffAssignment> list = new ArrayList<>();
        for (JsonNode n : root) {
            Instant assignedAt = n.hasNonNull("assignedAt") ? Instant.parse(n.get("assignedAt").asText()) : null;
            list.add(new EventStaffAssignment(n.get("eventId").asLong(), n.get("userId").asLong(), assignedAt));
        }
        return list;
    }

    public void assignEventStaff(long eventId, long userId) throws Exception {
        api.call(api.request("PUT", "/events/" + eventId + "/staff/" + userId, null), 200);
    }

    public void unassignEventStaff(long eventId, long userId) throws Exception {
        api.call(api.request("DELETE", "/events/" + eventId + "/staff/" + userId, null), 204);
    }

    public List<Event> listMyAssignedEvents() throws Exception {
        JsonNode root = api.call(api.request("GET", "/staff/events", null), 200);
        List<Event> list = new ArrayList<>();
        for (JsonNode n : root) {
            list.add(api.getMapper().treeToValue(n, Event.class));
        }
        return list;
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
