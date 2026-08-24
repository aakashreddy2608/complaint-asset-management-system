package com.example.demo.model;

import com.example.demo.model.enums.SlaStatus;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

// The two compound indexes below back Phase 9's analytics aggregations specifically:
// departmentId+createdAt supports every Supervisor-scoped (department + date range) aggregation,
// and createdAt+status supports Admin's system-wide date-ranged status/trend aggregations. Both
// follow MongoDB's Equality-Sort-Range guidance (equality field first) so a $match on department
// plus a createdAt range can use an index scan instead of a full collection scan as ticket volume
// grows - the single-field @Indexed annotations already on departmentId/createdAt/status remain
// for the existing simple equality lookups elsewhere and are not redundant with these.
@CompoundIndexes({
        @CompoundIndex(name = "departmentId_createdAt_idx", def = "{'departmentId': 1, 'createdAt': 1}"),
        @CompoundIndex(name = "createdAt_status_idx", def = "{'createdAt': 1, 'status': 1}")
})
@Document(collection = "tickets")
public class Ticket {

    @Id
    private String id;

    // Human-facing reference (HD-YYYY-XXXXXX), generated in a later phase. Unique-indexed so
    // MongoDB itself rejects a duplicate, not just an application-level check.
    @Indexed(unique = true)
    @NotBlank
    private String ticketId;

    @Indexed
    @NotBlank
    private String userId;
    private String userName;
    private String userEmail;

    @Indexed
    private String departmentId;
    private String departmentName;

    private String location;
    private String phone;

    @Indexed
    private String assetId;
    // References the company-configurable AssetType master data (Phase 7) rather than a fixed
    // enum, denormalized the same way categoryId/categoryName already are.
    private String assetTypeId;
    private String assetTypeName;

    private String categoryId;
    private String categoryName;

    @Indexed
    private TicketPriority priority;

    @NotBlank
    private String title;

    @NotBlank
    private String description;

    @Indexed
    private TicketStatus status;

    @Indexed
    private String assignedSupervisorId;

    @Indexed
    private String assignedTechnicianId;

    // Username of whoever performed the most recent assignment/reassignment (audit trail;
    // distinct from assignedSupervisorId, which identifies the supervisor owning the ticket).
    private String assignedBy;

    @Indexed
    private Instant createdAt;
    private Instant updatedAt;
    private Instant assignedAt;
    private Instant startedAt;
    private Instant resolvedAt;
    private Instant closedAt;

    // SLA deadlines, computed once at creation (and recomputed on priority change) from the
    // ticket's actual createdAt and the matching SlaRule - never from "now".
    private Instant responseDeadline;
    private Instant resolutionDeadline;

    // Set once, the first time the ticket receives a legitimate support action (assignment or
    // an internal note) - see SlaService for the exact rule. Never overwritten afterwards.
    private Instant firstResponseAt;

    // Last known SLA state as of the most recent recalculation (see SlaService); kept fresh
    // system-wide by SlaSchedulerService's periodic sweep (Phase 8), which is what makes it safe
    // for Phase 9's SLA analytics to aggregate directly on this field rather than recomputing SLA
    // status for every ticket in Java. Indexed since analytics now groups/filters on it.
    @Indexed
    private SlaStatus slaStatus;

    // Guards against re-notifying on every scheduler pass once a warning/breach notification has
    // already been raised for the ticket's current SLA cycle. Reset (see SlaService.applyDeadlines)
    // whenever the deadlines themselves are recomputed (priority change), and on reopen, since
    // either genuinely starts a fresh SLA cycle worth re-alerting on.
    private boolean slaAtRiskNotified = false;
    private boolean slaBreachedNotified = false;

    private String resolutionDetails;

    private String createdBy;
    private String updatedBy;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTicketId() {
        return ticketId;
    }

    public void setTicketId(String ticketId) {
        this.ticketId = ticketId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public String getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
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

    public String getAssetId() {
        return assetId;
    }

    public void setAssetId(String assetId) {
        this.assetId = assetId;
    }

    public String getAssetTypeId() {
        return assetTypeId;
    }

    public void setAssetTypeId(String assetTypeId) {
        this.assetTypeId = assetTypeId;
    }

    public String getAssetTypeName() {
        return assetTypeName;
    }

    public void setAssetTypeName(String assetTypeName) {
        this.assetTypeName = assetTypeName;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public TicketPriority getPriority() {
        return priority;
    }

    public void setPriority(TicketPriority priority) {
        this.priority = priority;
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

    public TicketStatus getStatus() {
        return status;
    }

    public void setStatus(TicketStatus status) {
        this.status = status;
    }

    public String getAssignedSupervisorId() {
        return assignedSupervisorId;
    }

    public void setAssignedSupervisorId(String assignedSupervisorId) {
        this.assignedSupervisorId = assignedSupervisorId;
    }

    public String getAssignedTechnicianId() {
        return assignedTechnicianId;
    }

    public void setAssignedTechnicianId(String assignedTechnicianId) {
        this.assignedTechnicianId = assignedTechnicianId;
    }

    public String getAssignedBy() {
        return assignedBy;
    }

    public void setAssignedBy(String assignedBy) {
        this.assignedBy = assignedBy;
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

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public void setAssignedAt(Instant assignedAt) {
        this.assignedAt = assignedAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(Instant closedAt) {
        this.closedAt = closedAt;
    }

    public Instant getResponseDeadline() {
        return responseDeadline;
    }

    public void setResponseDeadline(Instant responseDeadline) {
        this.responseDeadline = responseDeadline;
    }

    public Instant getResolutionDeadline() {
        return resolutionDeadline;
    }

    public void setResolutionDeadline(Instant resolutionDeadline) {
        this.resolutionDeadline = resolutionDeadline;
    }

    public Instant getFirstResponseAt() {
        return firstResponseAt;
    }

    public void setFirstResponseAt(Instant firstResponseAt) {
        this.firstResponseAt = firstResponseAt;
    }

    public SlaStatus getSlaStatus() {
        return slaStatus;
    }

    public void setSlaStatus(SlaStatus slaStatus) {
        this.slaStatus = slaStatus;
    }

    public boolean isSlaAtRiskNotified() {
        return slaAtRiskNotified;
    }

    public void setSlaAtRiskNotified(boolean slaAtRiskNotified) {
        this.slaAtRiskNotified = slaAtRiskNotified;
    }

    public boolean isSlaBreachedNotified() {
        return slaBreachedNotified;
    }

    public void setSlaBreachedNotified(boolean slaBreachedNotified) {
        this.slaBreachedNotified = slaBreachedNotified;
    }

    public String getResolutionDetails() {
        return resolutionDetails;
    }

    public void setResolutionDetails(String resolutionDetails) {
        this.resolutionDetails = resolutionDetails;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }
}
