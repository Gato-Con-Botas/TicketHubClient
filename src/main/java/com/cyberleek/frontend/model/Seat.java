package com.cyberleek.frontend.model;

public class Seat {
    private long id;
    private int seatNumber;
    private String status;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public int getSeatNumber() { return seatNumber; }
    public void setSeatNumber(int seatNumber) { this.seatNumber = seatNumber; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isAvailable() {
        return "AVAILABLE".equals(status);
    }
}
