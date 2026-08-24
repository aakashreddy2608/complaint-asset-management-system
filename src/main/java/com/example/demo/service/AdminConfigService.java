package com.example.demo.service;

import com.example.demo.dto.SystemConfigUpdateRequest;
import com.example.demo.model.SystemConfig;
import com.example.demo.model.User;
import com.example.demo.repository.SystemConfigRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.exception.TicketValidationException;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Minimal configuration foundation (Phase 7): a single settings document an administrator can
 * view/edit. See SystemConfig for the note on defaultTicketPrefix not yet being wired into
 * TicketIdGenerator.
 */
@Service
public class AdminConfigService {

    private final SystemConfigRepository systemConfigRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public AdminConfigService(SystemConfigRepository systemConfigRepository, UserRepository userRepository,
                               AuditLogService auditLogService) {
        this.systemConfigRepository = systemConfigRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public SystemConfig get() {
        return systemConfigRepository.findAll().stream().findFirst().orElseGet(this::createDefault);
    }

    public SystemConfig update(SystemConfigUpdateRequest request, String performedByUsername) {
        SystemConfig config = get();
        String previous = config.getOrganizationName() + " / " + config.getDefaultTicketPrefix() + " / " + config.getTimeZone();

        config.setOrganizationName(request.getOrganizationName().trim());
        config.setDefaultTicketPrefix(request.getDefaultTicketPrefix().trim());
        config.setTimeZone(request.getTimeZone().trim());
        config.setUpdatedAt(Instant.now());
        config.setUpdatedBy(performedByUsername);

        SystemConfig saved = systemConfigRepository.save(config);

        User performer = userRepository.findByUsername(performedByUsername)
                .orElseThrow(() -> new TicketValidationException("Authenticated user could not be resolved"));
        auditLogService.record("SYSTEM_CONFIG_UPDATED", "SYSTEM_CONFIG", saved.getId(), previous,
                saved.getOrganizationName() + " / " + saved.getDefaultTicketPrefix() + " / " + saved.getTimeZone(),
                null, performer);

        return saved;
    }

    private SystemConfig createDefault() {
        SystemConfig config = new SystemConfig();
        config.setOrganizationName("My Organization");
        config.setDefaultTicketPrefix("HD");
        config.setTimeZone("UTC");
        config.setUpdatedAt(Instant.now());
        return systemConfigRepository.save(config);
    }
}
