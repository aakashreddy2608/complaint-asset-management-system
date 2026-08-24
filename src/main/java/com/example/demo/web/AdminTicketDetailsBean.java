package com.example.demo.web;

import com.example.demo.dto.CancelTicketRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.SupervisorTicketDetailsResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketStateException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.service.AdminTicketService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;

// Same proven pattern as SupervisorTicketDetailsBean: ticketId is resolved off the raw
// request-parameter map (a hidden field in the form) so the Cancel button's
// rendered="#{...canCancel}" is evaluated correctly during decode, not just at render time.
@Named
@RequestScoped
public class AdminTicketDetailsBean {

    @Inject
    private AdminTicketService adminTicketService;

    private String ticketId;
    private SupervisorTicketDetailsResponse ticket;
    private List<TicketHistoryEntryResponse> history;
    private List<CommentResponse> publicComments;
    private List<CommentResponse> internalNotes;
    private String cancelReason;
    private boolean notFound;
    private boolean loaded;

    public void load() {
        loaded = true;
        if (!StringUtils.hasText(ticketId)) {
            notFound = true;
            return;
        }
        try {
            ticket = adminTicketService.getTicketDetails(ticketId);
            history = adminTicketService.getTicketHistory(ticketId);
            publicComments = adminTicketService.getComments(ticketId, false);
            internalNotes = adminTicketService.getComments(ticketId, true);
            notFound = false;
        } catch (TicketAccessException | TicketValidationException ex) {
            notFound = true;
        }
    }

    private String resolveTicketId() {
        if (!StringUtils.hasText(ticketId)) {
            FacesContext context = FacesContext.getCurrentInstance();
            if (context != null) {
                String raw = context.getExternalContext().getRequestParameterMap().get("ticketId");
                if (StringUtils.hasText(raw)) {
                    ticketId = raw;
                }
            }
        }
        return ticketId;
    }

    private void ensureLoaded() {
        resolveTicketId();
        if (!loaded && StringUtils.hasText(ticketId)) {
            load();
        }
    }

    public void cancel() {
        resolveTicketId();
        if (!StringUtils.hasText(cancelReason)) {
            addError("A cancellation reason is required.");
            return;
        }
        try {
            CancelTicketRequest request = new CancelTicketRequest();
            request.setReason(cancelReason);
            adminTicketService.cancelTicket(ticketId, request, currentUsername());
            cancelReason = null;
            load();
        } catch (TicketAccessException | TicketStateException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    private String currentUsername() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private void addError(String detail) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, "Action failed", detail));
    }

    public String getTicketId() {
        return ticketId;
    }

    public void setTicketId(String ticketId) {
        this.ticketId = ticketId;
    }

    public SupervisorTicketDetailsResponse getTicket() {
        ensureLoaded();
        return ticket;
    }

    public List<TicketHistoryEntryResponse> getHistory() {
        ensureLoaded();
        return history;
    }

    public List<CommentResponse> getPublicComments() {
        ensureLoaded();
        return publicComments;
    }

    public List<CommentResponse> getInternalNotes() {
        ensureLoaded();
        return internalNotes;
    }

    public boolean isNotFound() {
        ensureLoaded();
        return notFound;
    }

    public boolean isCanCancel() {
        ensureLoaded();
        return ticket != null
                && !"RESOLVED".equals(ticket.getStatus())
                && !"CLOSED".equals(ticket.getStatus())
                && !"CANCELLED".equals(ticket.getStatus())
                && !"REJECTED".equals(ticket.getStatus());
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }
}
