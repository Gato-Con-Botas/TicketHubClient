package com.cyberleek.frontend.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class SeatMap {
    private long zoneId;
    private long eventId;
    private String name;
    private BigDecimal price;
    private String currency;
    private List<SeatRow> rows = new ArrayList<>();

    public long getZoneId() { return zoneId; }
    public void setZoneId(long zoneId) { this.zoneId = zoneId; }

    public long getEventId() { return eventId; }
    public void setEventId(long eventId) { this.eventId = eventId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public List<SeatRow> getRows() { return rows; }
    public void setRows(List<SeatRow> rows) { this.rows = rows; }
}
