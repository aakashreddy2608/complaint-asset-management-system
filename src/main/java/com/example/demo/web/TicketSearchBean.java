package com.example.demo.web;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Named;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

// Small shared search box used from both dashboard.xhtml and my-tickets.xhtml. It only builds a
// navigation outcome - ticket-details.xhtml itself re-validates the ticket ID and re-checks
// ownership server-side, so this bean carries no authorization responsibility of its own.
@Named
@RequestScoped
public class TicketSearchBean {

    private String ticketId;

    public String search() {
        if (ticketId == null || ticketId.isBlank()) {
            return null;
        }
        String encoded = URLEncoder.encode(ticketId.trim(), StandardCharsets.UTF_8);
        return "ticket-details?faces-redirect=true&ticketId=" + encoded;
    }

    public String getTicketId() {
        return ticketId;
    }

    public void setTicketId(String ticketId) {
        this.ticketId = ticketId;
    }
}
