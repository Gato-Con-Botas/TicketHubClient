package com.cyberleek.frontend.model;

import java.time.Instant;

public class Ticket {
    private String id;
    private long purchaseId;
    private String status;
    private String accessGate;
    private Instant usedAt;
    private String qrImageUrl;
    private String signedToken;
    private long eventId;
    private String eventTitle;
    private Instant eventStartsAt;
    private String venueName;
    private String eventCity;
    private String eventStatus;
    private long zoneId;
    private String zoneName;
    private String zoneType;
    private Long seatId;
    private String rowLabel;
    private Integer seatNumber;
    private Instant issuedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public long getPurchaseId() { return purchaseId; }
    public void setPurchaseId(long purchaseId) { this.purchaseId = purchaseId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getAccessGate() { return accessGate; }
    public void setAccessGate(String accessGate) { this.accessGate = accessGate; }

    public Instant getUsedAt() { return usedAt; }
    public void setUsedAt(Instant usedAt) { this.usedAt = usedAt; }

    public String getQrImageUrl() { return qrImageUrl; }
    public void setQrImageUrl(String qrImageUrl) { this.qrImageUrl = qrImageUrl; }

    public String getSignedToken() { return signedToken; }
    public void setSignedToken(String signedToken) { this.signedToken = signedToken; }

    public long getEventId() { return eventId; }
    public void setEventId(long eventId) { this.eventId = eventId; }

    public String getEventTitle() { return eventTitle; }
    public void setEventTitle(String eventTitle) { this.eventTitle = eventTitle; }

    public Instant getEventStartsAt() { return eventStartsAt; }
    public void setEventStartsAt(Instant eventStartsAt) { this.eventStartsAt = eventStartsAt; }

    public String getVenueName() { return venueName; }
    public void setVenueName(String venueName) { this.venueName = venueName; }

    public String getEventCity() { return eventCity; }
    public void setEventCity(String eventCity) { this.eventCity = eventCity; }

    public String getEventStatus() { return eventStatus; }
    public void setEventStatus(String eventStatus) { this.eventStatus = eventStatus; }

    public long getZoneId() { return zoneId; }
    public void setZoneId(long zoneId) { this.zoneId = zoneId; }

    public String getZoneName() { return zoneName; }
    public void setZoneName(String zoneName) { this.zoneName = zoneName; }

    public String getZoneType() { return zoneType; }
    public void setZoneType(String zoneType) { this.zoneType = zoneType; }

    public Long getSeatId() { return seatId; }
    public void setSeatId(Long seatId) { this.seatId = seatId; }

    public String getRowLabel() { return rowLabel; }
    public void setRowLabel(String rowLabel) { this.rowLabel = rowLabel; }

    public Integer getSeatNumber() { return seatNumber; }
    public void setSeatNumber(Integer seatNumber) { this.seatNumber = seatNumber; }

    public Instant getIssuedAt() { return issuedAt; }
    public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }

    public String getSeatDisplay() {
        if (seatId != null && rowLabel != null && seatNumber != null) {
            return "Fila " + rowLabel + " · Asiento " + seatNumber;
        }
        return "General";
    }
}
