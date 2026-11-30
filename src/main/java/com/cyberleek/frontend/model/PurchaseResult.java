package com.cyberleek.frontend.model;

import java.util.ArrayList;
import java.util.List;

public class PurchaseResult {
    private Purchase purchase;
    private String ticketIssuance;
    private List<String> ticketIds = new ArrayList<>();

    public Purchase getPurchase() { return purchase; }
    public void setPurchase(Purchase purchase) { this.purchase = purchase; }

    public String getTicketIssuance() { return ticketIssuance; }
    public void setTicketIssuance(String ticketIssuance) { this.ticketIssuance = ticketIssuance; }

    public List<String> getTicketIds() { return ticketIds; }
    public void setTicketIds(List<String> ticketIds) { this.ticketIds = ticketIds; }
}
