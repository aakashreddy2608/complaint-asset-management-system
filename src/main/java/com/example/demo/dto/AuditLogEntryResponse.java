package com.example.demo.dto;

import java.time.Instant;

public class AuditLogEntryResponse {

    private final String action;
    private final String entityType;
    private final String entityId;
    private final String previousValue;
    private final String newValue;
    private final String details;
    private final String performedBy;
    private final String performedByRole;
    private final Instant timestamp;

    public AuditLogEntryResponse(String action, String entityType, String entityId, String previousValue,
                                  String newValue, String details, String performedBy, String performedByRole,
                                  Instant timestamp) {
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.previousValue = previousValue;
        this.newValue = newValue;
        this.details = details;
        this.performedBy = performedBy;
        this.performedByRole = performedByRole;
        this.timestamp = timestamp;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getPreviousValue() {
        return previousValue;
    }

    public String getNewValue() {
        return newValue;
    }

    public String getDetails() {
        return details;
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
