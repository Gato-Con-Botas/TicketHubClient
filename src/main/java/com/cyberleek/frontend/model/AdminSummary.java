package com.cyberleek.frontend.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class AdminSummary {
    private Instant generatedAt;
    private int eventsTotal;
    private Map<String, Integer> eventsByStatus = new HashMap<>();
    private int eventsUpcoming;
    private int venuesTotal;
    private Integer usersTotal;
    private Map<String, Integer> usersByRole = new HashMap<>();
    private Integer usersSuspended;
    private Integer salesPurchases;
    private BigDecimal salesGrossRevenue;
    private String salesCurrency;
    private Set<String> unavailableSections = new HashSet<>();

    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }

    public int getEventsTotal() { return eventsTotal; }
    public void setEventsTotal(int eventsTotal) { this.eventsTotal = eventsTotal; }

    public Map<String, Integer> getEventsByStatus() { return eventsByStatus; }
    public void setEventsByStatus(Map<String, Integer> eventsByStatus) { this.eventsByStatus = eventsByStatus; }

    public int getEventsUpcoming() { return eventsUpcoming; }
    public void setEventsUpcoming(int eventsUpcoming) { this.eventsUpcoming = eventsUpcoming; }

    public int getVenuesTotal() { return venuesTotal; }
    public void setVenuesTotal(int venuesTotal) { this.venuesTotal = venuesTotal; }

    public Integer getUsersTotal() { return usersTotal; }
    public void setUsersTotal(Integer usersTotal) { this.usersTotal = usersTotal; }

    public Map<String, Integer> getUsersByRole() { return usersByRole; }
    public void setUsersByRole(Map<String, Integer> usersByRole) { this.usersByRole = usersByRole; }

    public Integer getUsersSuspended() { return usersSuspended; }
    public void setUsersSuspended(Integer usersSuspended) { this.usersSuspended = usersSuspended; }

    public Integer getSalesPurchases() { return salesPurchases; }
    public void setSalesPurchases(Integer salesPurchases) { this.salesPurchases = salesPurchases; }

    public BigDecimal getSalesGrossRevenue() { return salesGrossRevenue; }
    public void setSalesGrossRevenue(BigDecimal salesGrossRevenue) { this.salesGrossRevenue = salesGrossRevenue; }

    public String getSalesCurrency() { return salesCurrency; }
    public void setSalesCurrency(String salesCurrency) { this.salesCurrency = salesCurrency; }

    public Set<String> getUnavailableSections() { return unavailableSections; }
    public void setUnavailableSections(Set<String> unavailableSections) { this.unavailableSections = unavailableSections; }
}
