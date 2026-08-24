package com.example.demo.service;

import com.example.demo.model.Ticket;
import com.example.demo.model.enums.SlaStatus;
import com.example.demo.model.enums.TicketStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure unit test - calculateStatus() never touches its repository fields, so SlaService can be
 * constructed with nulls here rather than mocking (no Mockito dependency needed for this).
 */
class SlaServiceTest {

    private final SlaService slaService = new SlaService(null, null, 0.8);

    @Test
    void withinSlaWhenFarFromDeadline() {
        Instant createdAt = Instant.now().minusSeconds(60);
        Instant deadline = createdAt.plusSeconds(1000);
        Ticket ticket = openTicket(createdAt, deadline);

        assertThat(slaService.calculateStatus(ticket, Instant.now())).isEqualTo(SlaStatus.WITHIN_SLA);
    }

    @Test
    void atRiskAtOrAboveThreshold() {
        Instant createdAt = Instant.now().minusSeconds(850);
        Instant deadline = createdAt.plusSeconds(1000);
        Ticket ticket = openTicket(createdAt, deadline);

        // 850/1000 = 85% elapsed, above the 80% at-risk threshold, deadline not yet passed.
        assertThat(slaService.calculateStatus(ticket, Instant.now())).isEqualTo(SlaStatus.AT_RISK);
    }

    @Test
    void breachedOncePastDeadline() {
        Instant createdAt = Instant.now().minusSeconds(2000);
        Instant deadline = createdAt.plusSeconds(1000);
        Ticket ticket = openTicket(createdAt, deadline);

        assertThat(slaService.calculateStatus(ticket, Instant.now())).isEqualTo(SlaStatus.BREACHED);
    }

    @Test
    void completedWithinSlaWhenResolvedBeforeDeadline() {
        Instant createdAt = Instant.now().minusSeconds(1000);
        Instant deadline = createdAt.plusSeconds(2000);
        Ticket ticket = openTicket(createdAt, deadline);
        ticket.setStatus(TicketStatus.RESOLVED);
        ticket.setResolvedAt(createdAt.plusSeconds(500));

        assertThat(slaService.calculateStatus(ticket, Instant.now())).isEqualTo(SlaStatus.COMPLETED_WITHIN_SLA);
    }

    @Test
    void completedAfterBreachWhenResolvedPastDeadline() {
        Instant createdAt = Instant.now().minusSeconds(3000);
        Instant deadline = createdAt.plusSeconds(1000);
        Ticket ticket = openTicket(createdAt, deadline);
        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setResolvedAt(createdAt.plusSeconds(2000));

        assertThat(slaService.calculateStatus(ticket, Instant.now())).isEqualTo(SlaStatus.COMPLETED_AFTER_BREACH);
    }

    @Test
    void cancelledTicketsAreSlaExempt() {
        Instant createdAt = Instant.now().minusSeconds(5000);
        Instant deadline = createdAt.plusSeconds(1000);
        Ticket ticket = openTicket(createdAt, deadline);
        ticket.setStatus(TicketStatus.CANCELLED);

        assertThat(slaService.calculateStatus(ticket, Instant.now())).isEqualTo(SlaStatus.WITHIN_SLA);
    }

    private Ticket openTicket(Instant createdAt, Instant resolutionDeadline) {
        Ticket ticket = new Ticket();
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticket.setCreatedAt(createdAt);
        ticket.setResolutionDeadline(resolutionDeadline);
        return ticket;
    }
}
