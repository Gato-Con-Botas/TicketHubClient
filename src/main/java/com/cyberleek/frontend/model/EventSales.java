package com.cyberleek.frontend.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class EventSales {
    private long eventId;
    private String currency;
    private int purchases;
    private int ticketsSold;
    private BigDecimal grossRevenue;
    private int capacity;
    private double occupancyRate;
    private List<ZoneSales> byZone = new ArrayList<>();
    private List<DaySales> byDay = new ArrayList<>();

    public long getEventId() { return eventId; }
    public void setEventId(long eventId) { this.eventId = eventId; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public int getPurchases() { return purchases; }
    public void setPurchases(int purchases) { this.purchases = purchases; }

    public int getTicketsSold() { return ticketsSold; }
    public void setTicketsSold(int ticketsSold) { this.ticketsSold = ticketsSold; }

    public BigDecimal getGrossRevenue() { return grossRevenue; }
    public void setGrossRevenue(BigDecimal grossRevenue) { this.grossRevenue = grossRevenue; }

    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }

    public double getOccupancyRate() { return occupancyRate; }
    public void setOccupancyRate(double occupancyRate) { this.occupancyRate = occupancyRate; }

    public List<ZoneSales> getByZone() { return byZone; }
    public void setByZone(List<ZoneSales> byZone) { this.byZone = byZone; }

    public List<DaySales> getByDay() { return byDay; }
    public void setByDay(List<DaySales> byDay) { this.byDay = byDay; }

    public static class ZoneSales {
        private long zoneId;
        private String name;
        private BigDecimal price;
        private int capacity;
        private int sold;
        private int reserved;
        private BigDecimal revenue;

        public long getZoneId() { return zoneId; }
        public void setZoneId(long zoneId) { this.zoneId = zoneId; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public BigDecimal getPrice() { return price; }
        public void setPrice(BigDecimal price) { this.price = price; }

        public int getCapacity() { return capacity; }
        public void setCapacity(int capacity) { this.capacity = capacity; }

        public int getSold() { return sold; }
        public void setSold(int sold) { this.sold = sold; }

        public int getReserved() { return reserved; }
        public void setReserved(int reserved) { this.reserved = reserved; }

        public BigDecimal getRevenue() { return revenue; }
        public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
    }

    public static class DaySales {
        private LocalDate date;
        private int purchases;
        private BigDecimal revenue;

        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) { this.date = date; }

        public int getPurchases() { return purchases; }
        public void setPurchases(int purchases) { this.purchases = purchases; }

        public BigDecimal getRevenue() { return revenue; }
        public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
    }
}
