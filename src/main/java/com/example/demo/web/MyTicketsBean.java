package com.example.demo.web;

import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.TicketSummaryResponse;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.service.TicketService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;

// Request-scoped by design: each pagination/filter click is a plain GET navigation
// (see my-tickets.xhtml's h:link + f:viewParam), so a fresh bean re-running a DB-level
// paginated query on every request is both simple and correctly scalable - no in-memory
// caching of "every ticket" is ever attempted.
@Named
@RequestScoped
public class MyTicketsBean {

    private static final int PAGE_SIZE = 10;

    @Inject
    private TicketService ticketService;

    private int page;
    private String status = "";
    private PagedResponse<TicketSummaryResponse> result;

    // Invoked by <f:event type="preRenderView"> after f:viewParam has populated page/status,
    // NOT @PostConstruct - a bean created during RESTORE_VIEW would run before those params
    // are applied and would always see the defaults.
    public void load() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        TicketStatus statusFilter = StringUtils.hasText(status) ? TicketStatus.valueOf(status) : null;
        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt"));
        result = ticketService.getMyTickets(username, statusFilter, pageable);
    }

    public List<TicketSummaryResponse> getTickets() {
        return result == null ? List.of() : result.getContent();
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public TicketStatus[] getStatuses() {
        return TicketStatus.values();
    }
}
