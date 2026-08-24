package com.example.demo.dto;

import java.time.Instant;

public class SupervisorTicketDetailsResponse {

    private final String ticketId;
    private final String title;
    private final String description;
    private final String categoryId;
    private final String categoryName;
    private final String priority;
    private final String status;

    private final String userName;
    private final String userEmail;
    private final String userPhone;
    private final String departmentId;
    private final String departmentName;
    private final String location;

    private final String assetId;
    private final String assetType;
    private final String assetSerialNumber;
    private final String assetManufacturer;
    private final String assetModel;

    private final String assignedSupervisorName;
    private final String assignedTechnicianId;
    private final String assignedTechnicianName;
    private final String assignedBy;
    private final Instant assignedAt;

    private final Instant responseDeadline;
    private final Instant resolutionDeadline;
    private final String slaStatus;
    private final Instant firstResponseAt;

    private final String resolutionDetails;

    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant startedAt;
    private final Instant resolvedAt;
    private final Instant closedAt;

    public SupervisorTicketDetailsResponse(String ticketId, String title, String description, String categoryId,
                                            String categoryName, String priority, String status, String userName,
                                            String userEmail, String userPhone, String departmentId,
                                            String departmentName, String location, String assetId, String assetType,
                                            String assetSerialNumber, String assetManufacturer, String assetModel,
                                            String assignedSupervisorName, String assignedTechnicianId,
                                            String assignedTechnicianName, String assignedBy, Instant assignedAt,
                                            Instant responseDeadline, Instant resolutionDeadline, String slaStatus,
                                            Instant firstResponseAt, String resolutionDetails, Instant createdAt,
                                            Instant updatedAt, Instant startedAt, Instant resolvedAt, Instant closedAt) {
        this.ticketId = ticketId;
        this.title = title;
        this.description = description;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.priority = priority;
        this.status = status;
        this.userName = userName;
        this.userEmail = userEmail;
        this.userPhone = userPhone;
        this.departmentId = departmentId;
        this.departmentName = departmentName;
        this.location = location;
        this.assetId = assetId;
        this.assetType = assetType;
        this.assetSerialNumber = assetSerialNumber;
        this.assetManufacturer = assetManufacturer;
        this.assetModel = assetModel;
        this.assignedSupervisorName = assignedSupervisorName;
        this.assignedTechnicianId = assignedTechnicianId;
        this.assignedTechnicianName = assignedTechnicianName;
        this.assignedBy = assignedBy;
        this.assignedAt = assignedAt;
        this.responseDeadline = responseDeadline;
        this.resolutionDeadline = resolutionDeadline;
        this.slaStatus = slaStatus;
        this.firstResponseAt = firstResponseAt;
        this.resolutionDetails = resolutionDetails;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.startedAt = startedAt;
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

    public String getCategoryId() {
        return categoryId;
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

    public String getUserName() {
        return userName;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public String getUserPhone() {
        return userPhone;
    }

    public String getDepartmentId() {
        return departmentId;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public String getLocation() {
        return location;
    }

    public String getAssetId() {
        return assetId;
    }

    public String getAssetType() {
        return assetType;
    }

    public String getAssetSerialNumber() {
        return assetSerialNumber;
    }

    public String getAssetManufacturer() {
        return assetManufacturer;
    }

    public String getAssetModel() {
        return assetModel;
    }

    public String getAssignedSupervisorName() {
        return assignedSupervisorName;
    }

    public String getAssignedTechnicianId() {
        return assignedTechnicianId;
    }

    public String getAssignedTechnicianName() {
        return assignedTechnicianName;
    }

    public String getAssignedBy() {
        return assignedBy;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public Instant getResponseDeadline() {
        return responseDeadline;
    }

    public Instant getResolutionDeadline() {
        return resolutionDeadline;
    }

    public String getSlaStatus() {
        return slaStatus;
    }

    public Instant getFirstResponseAt() {
        return firstResponseAt;
    }

    public String getResolutionDetails() {
        return resolutionDetails;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }
}
