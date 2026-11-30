package com.cyberleek.frontend.model;

import java.math.BigDecimal;

public class ReservationItem {
    private long zoneId;
    private String zoneName;
    private Long seatId;
    private String rowLabel;
    private Integer seatNumber;
    private int quantity;
    private BigDecimal unitPrice;

    public long getZoneId() { return zoneId; }
    public void setZoneId(long zoneId) { this.zoneId = zoneId; }

    public String getZoneName() { return zoneName; }
    public void setZoneName(String zoneName) { this.zoneName = zoneName; }

    public Long getSeatId() { return seatId; }
    public void setSeatId(Long seatId) { this.seatId = seatId; }

    public String getRowLabel() { return rowLabel; }
    public void setRowLabel(String rowLabel) { this.rowLabel = rowLabel; }

    public Integer getSeatNumber() { return seatNumber; }
    public void setSeatNumber(Integer seatNumber) { this.seatNumber = seatNumber; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public String getDisplayLabel() {
        if (seatId != null && rowLabel != null && seatNumber != null) {
            return zoneName + " · Asiento " + rowLabel + seatNumber;
        }
        return zoneName + " · General x" + quantity;
    }
}
