package com.example.demo.dto;

import java.time.Instant;

public class TechnicianTicketSummaryResponse {

    private final String ticketId;
    private final String title;
    private final String userName;
    private final String departmentName;
    private final String categoryName;
    private final String assetId;
    private final String priority;
    private final String status;
    private final String slaStatus;
    private final Instant createdAt;
    private final Instant updatedAt;

    public TechnicianTicketSummaryResponse(String ticketId, String title, String userName, String departmentName,
                                            String categoryName, String assetId, String priority, String status,
                                            String slaStatus, Instant createdAt, Instant updatedAt) {
        this.ticketId = ticketId;
        this.title = title;
        this.userName = userName;
        this.departmentName = departmentName;
        this.categoryName = categoryName;
        this.assetId = assetId;
        this.priority = priority;
        this.status = status;
        this.slaStatus = slaStatus;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getTitle() {
        return title;
    }

    public String getUserName() {
        return userName;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getAssetId() {
        return assetId;
    }

    public String getPriority() {
        return priority;
    }

    public String getStatus() {
        return status;
    }

    public String getSlaStatus() {
        return slaStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
