package com.example.demo.dto;

import java.time.Instant;

public class TicketSummaryResponse {

    private final String ticketId;
    private final String title;
    private final String categoryName;
    private final String priority;
    private final String status;
    private final String assetId;
    private final Instant createdAt;
    private final Instant updatedAt;

    public TicketSummaryResponse(String ticketId, String title, String categoryName, String priority,
                                  String status, String assetId, Instant createdAt, Instant updatedAt) {
        this.ticketId = ticketId;
        this.title = title;
        this.categoryName = categoryName;
        this.priority = priority;
        this.status = status;
        this.assetId = assetId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getTitle() {
        return title;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getPriority() {
        return priority;
    }

    public String getStatus() {
        return status;
    }

    public String getAssetId() {
        return assetId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
