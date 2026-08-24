package com.example.demo.web;

import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.TechnicianTicketSummaryResponse;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.service.TechnicianTicketService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;

// Request-scoped: each pagination/filter/search click is a plain GET navigation (see tickets.xhtml's
// h:link + f:viewParam), so a fresh bean re-running a DB-level paginated+filtered query on every
// request is both simple and correctly scalable. Every query is always additionally scoped to the
// authenticated technician's own id server-side (see TechnicianTicketService.searchMyTickets) -
// the search fields here are just optional narrowing, never a way to widen scope.
@Named
@RequestScoped
public class TechnicianTicketsBean {

    private static final int PAGE_SIZE = 10;

    @Inject
    private TechnicianTicketService technicianTicketService;

    private int page;
    private String status = "";
    private String ticketIdQuery = "";
    private String titleQuery = "";
    private String priority = "";
    private PagedResponse<TechnicianTicketSummaryResponse> result;

    public void load() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        TicketStatus statusFilter = StringUtils.hasText(status) ? TicketStatus.valueOf(status) : null;
        TicketPriority priorityFilter = StringUtils.hasText(priority) ? TicketPriority.valueOf(priority) : null;
        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt"));
        result = technicianTicketService.searchMyTickets(username, ticketIdQuery, titleQuery,
                statusFilter, priorityFilter, pageable);
    }

    public List<TechnicianTicketSummaryResponse> getTickets() {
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

    public String getTicketIdQuery() {
        return ticketIdQuery;
    }

    public void setTicketIdQuery(String ticketIdQuery) {
        this.ticketIdQuery = ticketIdQuery;
    }

    public String getTitleQuery() {
        return titleQuery;
    }

    public void setTitleQuery(String titleQuery) {
        this.titleQuery = titleQuery;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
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

    public TicketPriority[] getPriorities() {
        return TicketPriority.values();
    }
}
