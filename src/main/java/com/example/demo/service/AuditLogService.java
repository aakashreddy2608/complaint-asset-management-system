package com.example.demo.service;

import com.example.demo.dto.AuditLogEntryResponse;
import com.example.demo.dto.PagedResponse;
import com.example.demo.model.AuditLog;
import com.example.demo.model.User;
import com.example.demo.repository.AuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Records non-ticket administrative actions (user/master-data/config changes). Ticket lifecycle
 * events continue to go through TicketHistory (keyed by ticketId) - this is a deliberately
 * separate, smaller concern.
 */
@Service
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void record(String action, String entityType, String entityId, String previousValue, String newValue,
                        String details, User performer) {
        try {
            AuditLog entry = new AuditLog();
            entry.setAction(action);
            entry.setEntityType(entityType);
            entry.setEntityId(entityId);
            entry.setPreviousValue(previousValue);
            entry.setNewValue(newValue);
            entry.setDetails(details);
            entry.setPerformedBy(performer.getUsername());
            entry.setPerformedByRole(performer.getRole().name());
            entry.setTimestamp(Instant.now());
            auditLogRepository.save(entry);
        } catch (Exception ex) {
            // Best-effort, matching the same tradeoff as TicketHistory: the primary action has
            // already succeeded and durably persisted; a lost audit entry is logged, not thrown.
            log.error("Failed to record audit log entry: {} {} {}", action, entityType, entityId, ex);
        }
    }

    public PagedResponse<AuditLogEntryResponse> list(String entityType, Pageable pageable) {
        Page<AuditLog> page = StringUtils.hasText(entityType)
                ? auditLogRepository.findByEntityTypeOrderByTimestampDesc(entityType, pageable)
                : auditLogRepository.findAllByOrderByTimestampDesc(pageable);

        List<AuditLogEntryResponse> content = page.getContent().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());

        return new PagedResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    private AuditLogEntryResponse toResponse(AuditLog entry) {
        return new AuditLogEntryResponse(
                entry.getAction(),
                entry.getEntityType(),
                entry.getEntityId(),
                entry.getPreviousValue(),
                entry.getNewValue(),
                entry.getDetails(),
                entry.getPerformedBy(),
                entry.getPerformedByRole(),
                entry.getTimestamp());
    }
}
