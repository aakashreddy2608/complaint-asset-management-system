package com.example.demo.service;

import com.example.demo.model.Ticket;
import com.example.demo.model.TicketHistory;
import com.example.demo.model.enums.NotificationType;
import com.example.demo.model.enums.SlaStatus;
import com.example.demo.repository.TicketHistoryRepository;
import com.example.demo.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Proactive SLA monitoring: the only place in this codebase that recalculates SLA status for a
 * ticket nobody is actively looking at (SlaService.refresh() otherwise only runs reactively, when
 * a supervisor reads a ticket). Runs on a fixed interval, sweeps every currently-open ticket
 * system-wide, and raises an SLA_AT_RISK / SLA_BREACHED notification (plus, on breach, an admin
 * escalation) exactly once per ticket per SLA cycle - see Ticket.slaAtRiskNotified/
 * slaBreachedNotified, which is the actual duplicate-notification guard; the scheduler itself is
 * free to re-run as often as configured without re-alerting anyone.
 */
@Service
public class SlaSchedulerService {

    private static final Logger log = LoggerFactory.getLogger(SlaSchedulerService.class);

    private final TicketRepository ticketRepository;
    private final TicketHistoryRepository ticketHistoryRepository;
    private final SlaService slaService;
    private final NotificationService notificationService;

    public SlaSchedulerService(TicketRepository ticketRepository,
                                TicketHistoryRepository ticketHistoryRepository,
                                SlaService slaService,
                                NotificationService notificationService) {
        this.ticketRepository = ticketRepository;
        this.ticketHistoryRepository = ticketHistoryRepository;
        this.slaService = slaService;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedRateString = "${sla.scheduler.interval-ms:60000}")
    public void evaluateSlaForOpenTickets() {
        List<Ticket> openTickets = ticketRepository.findByStatusIn(new ArrayList<>(SlaService.OPEN_STATUSES));
        for (Ticket ticket : openTickets) {
            try {
                evaluate(ticket);
            } catch (Exception ex) {
                // One ticket's evaluation failing must not stop the rest of the sweep.
                log.error("SLA evaluation failed for ticket {}", ticket.getTicketId(), ex);
            }
        }
    }

    private void evaluate(Ticket ticket) {
        SlaStatus before = ticket.getSlaStatus();
        // Recalculates slaStatus and - on a fresh transition into BREACHED - writes the
        // SLA_BREACHED TicketHistory entry itself; this method only adds the notification layer
        // on top, keyed off the ticket's own persisted flags rather than the before/after
        // comparison (which would re-fire every run if the ticket's state ever briefly toggled).
        SlaStatus after = slaService.refresh(ticket);
        boolean dirty = before != after;

        if (after == SlaStatus.AT_RISK && !ticket.isSlaAtRiskNotified()) {
            ticket.setSlaAtRiskNotified(true);
            dirty = true;
            notificationService.notifyTicketSupervisors(ticket, NotificationType.SLA_AT_RISK, "SLA Warning",
                    "Complaint " + ticket.getTicketId() + " is approaching its resolution SLA deadline.");
        }

        if (after == SlaStatus.BREACHED && !ticket.isSlaBreachedNotified()) {
            ticket.setSlaBreachedNotified(true);
            dirty = true;
            escalateBreach(ticket);
        }

        if (dirty) {
            ticketRepository.save(ticket);
        }
    }

    /**
     * Escalation foundation: level 1 notifies the ticket's own supervisor (or the department's
     * supervisors if nobody has claimed it yet); level 2 notifies every admin. Both levels fire
     * together on first breach detection - there is no reason to delay the admin notification
     * behind a separate timer for this phase, but each level is its own method/notification type
     * so a future phase could space them out without restructuring this class.
     */
    private void escalateBreach(Ticket ticket) {
        notificationService.notifyTicketSupervisors(ticket, NotificationType.SLA_BREACHED, "SLA Breached",
                "Complaint " + ticket.getTicketId() + " has exceeded its resolution SLA.");

        notificationService.notifyAdmins(NotificationType.TICKET_ESCALATED, ticket.getTicketId(), "Complaint Escalated",
                "Complaint " + ticket.getTicketId() + " breached its SLA and has been escalated for College Administrator attention.");

        recordEscalationHistory(ticket);
    }

    private void recordEscalationHistory(Ticket ticket) {
        try {
            TicketHistory history = new TicketHistory();
            history.setTicketId(ticket.getTicketId());
            history.setAction("TICKET_ESCALATED");
            history.setComment("Escalated to admin after SLA breach.");
            history.setPerformedBy("SYSTEM");
            history.setPerformedByRole("SYSTEM");
            history.setTimestamp(Instant.now());
            ticketHistoryRepository.save(history);
        } catch (Exception ex) {
            log.error("Failed to record TICKET_ESCALATED history for {}", ticket.getTicketId(), ex);
        }
    }
}
