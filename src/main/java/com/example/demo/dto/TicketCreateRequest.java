package com.example.demo.dto;

import com.example.demo.model.enums.TicketPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class TicketCreateRequest {

    // Optional: references the company-configurable AssetType master data (Phase 7). A known
    // asset tag (assetId below) lets the service look up and trust the Asset record's own type
    // instead; this field is only a fallback hint used when no assetId is given.
    private String assetTypeId;

    @Size(max = 50)
    private String assetId;

    @NotBlank
    private String departmentId;

    @Size(max = 200)
    private String location;

    @Pattern(regexp = "^$|^[0-9+()\\-\\s]{7,20}$", message = "Invalid phone number format")
    private String phone;

    @NotBlank
    @Size(max = 150)
    private String title;

    @NotBlank
    @Size(max = 4000)
    private String description;

    @NotBlank
    private String categoryId;

    @NotNull
    private TicketPriority priority;

    public String getAssetTypeId() {
        return assetTypeId;
    }

    public void setAssetTypeId(String assetTypeId) {
        this.assetTypeId = assetTypeId;
    }

    public String getAssetId() {
        return assetId;
    }

    public void setAssetId(String assetId) {
        this.assetId = assetId;
    }

    public String getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public TicketPriority getPriority() {
        return priority;
    }

    public void setPriority(TicketPriority priority) {
        this.priority = priority;
    }
}
