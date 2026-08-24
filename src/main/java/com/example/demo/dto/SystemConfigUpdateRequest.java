package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

public class SystemConfigUpdateRequest {

    @NotBlank
    private String organizationName;

    @NotBlank
    private String defaultTicketPrefix;

    @NotBlank
    private String timeZone;

    public String getOrganizationName() {
        return organizationName;
    }

    public void setOrganizationName(String organizationName) {
        this.organizationName = organizationName;
    }

    public String getDefaultTicketPrefix() {
        return defaultTicketPrefix;
    }

    public void setDefaultTicketPrefix(String defaultTicketPrefix) {
        this.defaultTicketPrefix = defaultTicketPrefix;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }
}
