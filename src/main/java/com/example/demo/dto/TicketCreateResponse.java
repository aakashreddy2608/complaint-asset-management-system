package com.example.demo.dto;

import java.time.Instant;

public class TicketCreateResponse {

    private final String ticketId;
    private final String status;
    private final Instant createdAt;
    private final String message;

    public TicketCreateResponse(String ticketId, String status, Instant createdAt, String message) {
        this.ticketId = ticketId;
        this.status = status;
        this.createdAt = createdAt;
        this.message = message;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getMessage() {
        return message;
    }
}
