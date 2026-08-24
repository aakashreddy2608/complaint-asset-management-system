package com.example.demo.model;

import jakarta.validation.constraints.NotBlank;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

// Company-configurable master data (Phase 7): lets an administrator define their own office/site
// list (e.g. "Hyderabad - Head Office", "Warehouse 1") without a code change. Mirrors
// Department/Category's existing shape. Ticket.location/User.location remain free-text fields
// for now (unchanged, to avoid a risky schema migration) - the raise-ticket form's location
// input is backed by this list instead of a hardcoded dropdown.
@Document(collection = "locations")
public class Location {

    @Id
    private String id;

    @Indexed(unique = true)
    @NotBlank
    private String code;

    @NotBlank
    private String name;

    private String address;

    private boolean active = true;

    private Instant createdAt;
    private Instant updatedAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
