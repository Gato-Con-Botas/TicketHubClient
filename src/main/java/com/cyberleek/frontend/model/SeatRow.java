package com.cyberleek.frontend.model;

import java.util.ArrayList;
import java.util.List;

public class SeatRow {
    private String rowLabel;
    private List<Seat> seats = new ArrayList<>();

    public String getRowLabel() { return rowLabel; }
    public void setRowLabel(String rowLabel) { this.rowLabel = rowLabel; }

    public List<Seat> getSeats() { return seats; }
    public void setSeats(List<Seat> seats) { this.seats = seats; }
}
