package com.example.demo.dto;

import java.time.Instant;

public class TicketDetailsResponse {

    private final String ticketId;
    private final String title;
    private final String description;
    private final String categoryName;
    private final String priority;
    private final String status;
    private final String assetId;
    private final String assetType;
    private final String location;
    private final String phone;
    private final String userName;
    private final String departmentName;
    private final String supervisorName;
    private final String technicianName;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant resolvedAt;
    private final Instant closedAt;

    public TicketDetailsResponse(String ticketId, String title, String description, String categoryName,
                                  String priority, String status, String assetId, String assetType,
                                  String location, String phone, String userName, String departmentName,
                                  String supervisorName, String technicianName, Instant createdAt,
                                  Instant updatedAt, Instant resolvedAt, Instant closedAt) {
        this.ticketId = ticketId;
        this.title = title;
        this.description = description;
        this.categoryName = categoryName;
        this.priority = priority;
        this.status = status;
        this.assetId = assetId;
        this.assetType = assetType;
        this.location = location;
        this.phone = phone;
        this.userName = userName;
        this.departmentName = departmentName;
        this.supervisorName = supervisorName;
        this.technicianName = technicianName;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.resolvedAt = resolvedAt;
        this.closedAt = closedAt;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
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

    public String getAssetType() {
        return assetType;
    }

    public String getLocation() {
        return location;
    }

    public String getPhone() {
        return phone;
    }

    public String getUserName() {
        return userName;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public String getSupervisorName() {
        return supervisorName;
    }

    public String getTechnicianName() {
        return technicianName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }
}
