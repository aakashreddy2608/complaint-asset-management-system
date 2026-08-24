package com.example.demo.service;

import com.example.demo.model.SlaRule;
import com.example.demo.model.Ticket;
import com.example.demo.model.TicketHistory;
import com.example.demo.model.enums.SlaStatus;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.repository.SlaRuleRepository;
import com.example.demo.repository.TicketHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

/**
 * SLA calculation engine. Deadlines are computed once from a ticket's actual createdAt and the
 * matching {@link SlaRule} (never hardcoded, never from "now"); SLA status is recalculated
 * lazily whenever a ticket is read by a supervisor (dashboard, queue, details), rather than by a
 * background job - this phase only builds the calculation foundation, not a scheduler.
 */
@Service
public class SlaService {

    private static final Logger log = LoggerFactory.getLogger(SlaService.class);

    // A ticket is still "open" (subject to an active resolution deadline) in these statuses.
    // CANCELLED/REJECTED tickets are considered SLA-exempt once in that state, and
    // RESOLVED/CLOSED are evaluated via their completion timestamp instead of "now". Public so
    // callers (e.g. a department's live at-risk/breached dashboard count) can bound their own
    // queries to the same "currently open" definition without duplicating the status list.
    public static final Set<TicketStatus> OPEN_STATUSES = EnumSet.of(
            TicketStatus.NEW, TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS,
            TicketStatus.WAITING_FOR_USER, TicketStatus.REOPENED);

    private static final Set<TicketStatus> COMPLETED_STATUSES = EnumSet.of(TicketStatus.RESOLVED, TicketStatus.CLOSED);

    private final SlaRuleRepository slaRuleRepository;
    private final TicketHistoryRepository ticketHistoryRepository;
    private final double atRiskThreshold;

    public SlaService(SlaRuleRepository slaRuleRepository,
                       TicketHistoryRepository ticketHistoryRepository,
                       @Value("${sla.at-risk-threshold:0.8}") double atRiskThreshold) {
        this.slaRuleRepository = slaRuleRepository;
        this.ticketHistoryRepository = ticketHistoryRepository;
        this.atRiskThreshold = atRiskThreshold;
    }

    /**
     * Computes and sets responseDeadline/resolutionDeadline on the ticket from its actual
     * createdAt and the active SlaRule for its priority. Called on creation and again whenever
     * priority changes (recalculated from the ORIGINAL createdAt, not from the change time, so
     * changing priority does not silently grant extra time already elapsed).
     */
    public void applyDeadlines(Ticket ticket) {
        TicketPriority priority = ticket.getPriority();
        Instant createdAt = ticket.getCreatedAt();
        if (priority == null || createdAt == null) {
            return;
        }

        SlaRule rule = slaRuleRepository.findByPriority(priority).orElse(null);
        if (rule == null || !rule.isActive()) {
            log.warn("No active SLA rule found for priority {} - SLA deadlines left unset for ticket {}",
                    priority, ticket.getTicketId());
            ticket.setResponseDeadline(null);
            ticket.setResolutionDeadline(null);
            return;
        }

        ticket.setResponseDeadline(createdAt.plusSeconds(rule.getResponseTimeMinutes() * 60L));
        ticket.setResolutionDeadline(createdAt.plusSeconds(rule.getResolutionTimeMinutes() * 60L));

        // A recomputed deadline (e.g. a priority change) starts a fresh SLA cycle - any
        // warning/breach notification already sent applied to the OLD deadline and must not
        // silently suppress a new one against the new deadline.
        ticket.setSlaAtRiskNotified(false);
        ticket.setSlaBreachedNotified(false);
    }

    /**
     * Pure calculation of a ticket's current SLA status - does not read or write anything.
     *
     * COMPLETED_WITHIN_SLA / COMPLETED_AFTER_BREACH: ticket is RESOLVED or CLOSED; compares the
     *   actual resolvedAt against the original resolutionDeadline.
     * BREACHED: still open and the resolution deadline has already passed.
     * AT_RISK: still open, not yet breached, but at least {@code atRiskThreshold} (default 80%)
     *   of the time between createdAt and resolutionDeadline has elapsed.
     * WITHIN_SLA: still open and below the at-risk threshold.
     * CANCELLED/REJECTED tickets are SLA-exempt (WITHIN_SLA) - they were never delivered on, but
     *   also never breached a commitment that still applied.
     */
    public SlaStatus calculateStatus(Ticket ticket, Instant now) {
        TicketStatus status = ticket.getStatus();
        Instant resolutionDeadline = ticket.getResolutionDeadline();

        if (COMPLETED_STATUSES.contains(status)) {
            if (resolutionDeadline == null || ticket.getResolvedAt() == null) {
                return SlaStatus.COMPLETED_WITHIN_SLA;
            }
            return ticket.getResolvedAt().isAfter(resolutionDeadline)
                    ? SlaStatus.COMPLETED_AFTER_BREACH
                    : SlaStatus.COMPLETED_WITHIN_SLA;
        }

        if (!OPEN_STATUSES.contains(status) || resolutionDeadline == null || ticket.getCreatedAt() == null) {
            // CANCELLED/REJECTED, or a ticket with no computable deadline (e.g. no SLA rule).
            return SlaStatus.WITHIN_SLA;
        }

        if (now.isAfter(resolutionDeadline)) {
            return SlaStatus.BREACHED;
        }

        Duration total = Duration.between(ticket.getCreatedAt(), resolutionDeadline);
        Duration elapsed = Duration.between(ticket.getCreatedAt(), now);
        if (total.isZero() || total.isNegative()) {
            return SlaStatus.AT_RISK;
        }

        double fractionElapsed = elapsed.toMillis() / (double) total.toMillis();
        return fractionElapsed >= atRiskThreshold ? SlaStatus.AT_RISK : SlaStatus.WITHIN_SLA;
    }

    /**
     * Recalculates the ticket's SLA status and updates the stored {@code slaStatus} field so
     * reads stay accurate. On a fresh transition INTO BREACHED, also writes a single SLA_BREACHED
     * TicketHistory event (performedBy "SYSTEM") - the escalation foundation for this phase.
     * Does not save the ticket itself; the caller persists it as part of its own save.
     *
     * @return the freshly computed status
     */
    public SlaStatus refresh(Ticket ticket) {
        SlaStatus previous = ticket.getSlaStatus();
        SlaStatus current = calculateStatus(ticket, Instant.now());
        ticket.setSlaStatus(current);

        if (current == SlaStatus.BREACHED && previous != SlaStatus.BREACHED) {
            recordBreachEscalation(ticket);
        }

        return current;
    }

    private void recordBreachEscalation(Ticket ticket) {
        try {
            TicketHistory history = new TicketHistory();
            history.setTicketId(ticket.getTicketId());
            history.setAction("SLA_BREACHED");
            history.setPreviousValue(null);
            history.setNewValue(SlaStatus.BREACHED.name());
            history.setComment("Resolution SLA deadline passed without resolution.");
            history.setPerformedBy("SYSTEM");
            history.setPerformedByRole("SYSTEM");
            history.setTimestamp(Instant.now());
            ticketHistoryRepository.save(history);
        } catch (Exception ex) {
            log.error("Failed to record SLA_BREACHED escalation for {}", ticket.getTicketId(), ex);
        }
    }
}
