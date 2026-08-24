package com.example.demo.dto;

import java.time.Instant;

// Never includes passwordHash - this is the only shape a User is ever returned in from the
// Admin API.
public class UserSummaryResponse {

    private final String id;
    private final String username;
    private final String name;
    private final String email;
    private final String phone;
    private final String role;
    private final String departmentId;
    private final String departmentName;
    private final String location;
    private final boolean active;
    private final Instant createdAt;

    public UserSummaryResponse(String id, String username, String name, String email, String phone, String role,
                                String departmentId, String departmentName, String location, boolean active,
                                Instant createdAt) {
        this.id = id;
        this.username = username;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.departmentId = departmentId;
        this.departmentName = departmentName;
        this.location = location;
        this.active = active;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getRole() {
        return role;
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

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
