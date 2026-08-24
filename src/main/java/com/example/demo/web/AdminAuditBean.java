package com.example.demo.web;

import com.example.demo.dto.AuditLogEntryResponse;
import com.example.demo.dto.PagedResponse;
import com.example.demo.service.AuditLogService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.util.StringUtils;

import java.util.List;

// Read-only, GET-only navigation - no postback actions at all, so none of the JSF
// decode-timing pitfalls hit elsewhere in this project apply here.
@Named
@RequestScoped
public class AdminAuditBean {

    private static final int PAGE_SIZE = 20;

    @Inject
    private AuditLogService auditLogService;

    private int page;
    private String entityType = "";
    private PagedResponse<AuditLogEntryResponse> result;

    public void load() {
        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "timestamp"));
        result = auditLogService.list(StringUtils.hasText(entityType) ? entityType : null, pageable);
    }

    public List<AuditLogEntryResponse> getEntries() {
        return result == null ? List.of() : result.getContent();
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    public long getTotalElements() {
        return result == null ? 0 : result.getTotalElements();
    }

    public int getTotalPages() {
        return result == null ? 0 : result.getTotalPages();
    }

    public boolean isHasNext() {
        return result != null && page < result.getTotalPages() - 1;
    }

    public boolean isHasPrevious() {
        return page > 0;
    }
}
