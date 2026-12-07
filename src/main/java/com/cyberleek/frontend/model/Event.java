package com.cyberleek.frontend.model;

import java.time.Instant;

public class Event {
    private long id;
    private long organizerId;
    private String title;
    private String description;
    private String category;
    private Instant startsAt;
    private Instant doorsOpenAt;
    private Instant endsAt;
    private String ageRestriction;
    private String lineup;
    private String accessPolicy;
    private String status;
    private String posterUrl;
    private Venue venue;
    private Instant createdAt;
    private Instant updatedAt;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getOrganizerId() { return organizerId; }
    public void setOrganizerId(long organizerId) { this.organizerId = organizerId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }

    public Instant getDoorsOpenAt() { return doorsOpenAt; }
    public void setDoorsOpenAt(Instant doorsOpenAt) { this.doorsOpenAt = doorsOpenAt; }

    public Instant getEndsAt() { return endsAt; }
    public void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }

    public String getAgeRestriction() { return ageRestriction; }
    public void setAgeRestriction(String ageRestriction) { this.ageRestriction = ageRestriction; }

    public String getLineup() { return lineup; }
    public void setLineup(String lineup) { this.lineup = lineup; }

    public String getAccessPolicy() { return accessPolicy; }
    public void setAccessPolicy(String accessPolicy) { this.accessPolicy = accessPolicy; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPosterUrl() { return posterUrl; }
    public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }

    public Venue getVenue() { return venue; }
    public void setVenue(Venue venue) { this.venue = venue; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public String toString() {
        return title + (venue != null ? " - " + venue.getCity() : "");
    }
}
