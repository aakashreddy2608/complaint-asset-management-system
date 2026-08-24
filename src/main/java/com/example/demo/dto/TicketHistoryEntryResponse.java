package com.example.demo.dto;

import java.time.Instant;

public class TicketHistoryEntryResponse {

    private final String action;
    private final String previousValue;
    private final String newValue;
    private final String comment;
    private final String performedBy;
    private final String performedByRole;
    private final Instant timestamp;

    public TicketHistoryEntryResponse(String action, String previousValue, String newValue, String comment,
                                       String performedBy, String performedByRole, Instant timestamp) {
        this.action = action;
        this.previousValue = previousValue;
        this.newValue = newValue;
        this.comment = comment;
        this.performedBy = performedBy;
        this.performedByRole = performedByRole;
        this.timestamp = timestamp;
    }

    public String getAction() {
        return action;
    }

    public String getPreviousValue() {
        return previousValue;
    }

    public String getNewValue() {
        return newValue;
    }

    public String getComment() {
        return comment;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public String getPerformedByRole() {
        return performedByRole;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}
