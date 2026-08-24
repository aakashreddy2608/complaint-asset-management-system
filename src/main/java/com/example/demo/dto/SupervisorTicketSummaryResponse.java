package com.example.demo.dto;

import java.time.Instant;

public class SupervisorTicketSummaryResponse {

    private final String ticketId;
    private final String title;
    private final String userName;
    private final String departmentName;
    private final String assetId;
    private final String categoryName;
    private final String priority;
    private final String status;
    private final String slaStatus;
    private final String assignedTechnicianName;
    private final Instant createdAt;

    public SupervisorTicketSummaryResponse(String ticketId, String title, String userName, String departmentName,
                                            String assetId, String categoryName, String priority, String status,
                                            String slaStatus, String assignedTechnicianName, Instant createdAt) {
        this.ticketId = ticketId;
        this.title = title;
        this.userName = userName;
        this.departmentName = departmentName;
        this.assetId = assetId;
        this.categoryName = categoryName;
        this.priority = priority;
        this.status = status;
        this.slaStatus = slaStatus;
        this.assignedTechnicianName = assignedTechnicianName;
        this.createdAt = createdAt;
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

    public String getAssetId() {
        return assetId;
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

    public String getSlaStatus() {
        return slaStatus;
    }

    public String getAssignedTechnicianName() {
        return assignedTechnicianName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
