package com.example.demo.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

// Minimal configuration foundation (Phase 7): a single document holding organization-level
// settings an administrator can view/edit. Deliberately small in scope - "provide genuine value,
// don't over-engineer." Note: defaultTicketPrefix is stored here for visibility/future use but
// is NOT yet wired into TicketIdGenerator, which still generates the fixed "HD-" prefix; rewiring
// a concurrency-critical, already-proven ID generator was judged out of scope for this phase.
@Document(collection = "system_config")
public class SystemConfig {

    @Id
    private String id;

    private String organizationName;
    private String defaultTicketPrefix;
    private String timeZone;

    private Instant updatedAt;
    private String updatedBy;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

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

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }
}
