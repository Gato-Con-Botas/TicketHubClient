package com.cyberleek.frontend.model;

import java.math.BigDecimal;

public class ZoneAvailability {
    private long id;
    private String name;
    private String type;
    private BigDecimal price;
    private String currency;
    private int capacity;
    private int available;
    private boolean soldOut;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }

    public int getAvailable() { return available; }
    public void setAvailable(int available) { this.available = available; }

    public boolean isSoldOut() { return soldOut; }
    public void setSoldOut(boolean soldOut) { this.soldOut = soldOut; }

    public boolean isNumbered() {
        return "NUMBERED".equals(type);
    }
}
