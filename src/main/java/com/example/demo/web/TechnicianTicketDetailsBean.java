package com.example.demo.web;

import com.example.demo.dto.ChangeStatusRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.InternalNoteRequest;
import com.example.demo.dto.ResolveTicketRequest;
import com.example.demo.dto.SupervisorTicketDetailsResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketStateException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.service.TechnicianTicketService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;

// Request-scoped. ticketId is read directly off the raw request-parameter map (see
// resolveTicketId()), matching SupervisorTicketDetailsBean's established pattern - Mojarra applies
// <f:viewParam>/<f:event type="preRenderView"> too late for a commandButton's rendered="#{...}"
// attribute (evaluated during APPLY_REQUEST_VALUES). Every action re-verifies ticket ownership
// server-side via TechnicianTicketService - a technician can never act on a ticket that isn't
// actually assigned to them, regardless of what ticketId a forged request names.
@Named
@RequestScoped
public class TechnicianTicketDetailsBean {

    @Inject
    private TechnicianTicketService technicianTicketService;

    private String ticketId;
    private SupervisorTicketDetailsResponse ticket;
    private List<TicketHistoryEntryResponse> history;
    private List<CommentResponse> publicComments;
    private List<CommentResponse> internalNotes;
    private boolean notFound;
    private boolean loaded;

    private TicketStatus selectedStatus;
    private String statusComment;
    private String resolutionDetailsInput;
    private String newNote;
    private String newPublicComment;

    public void load() {
        loaded = true;
        if (!StringUtils.hasText(ticketId)) {
            notFound = true;
            return;
        }
        try {
            String username = currentUsername();
            ticket = technicianTicketService.getTicketDetails(ticketId, username);
            history = technicianTicketService.getTicketHistory(ticketId, username);
            publicComments = technicianTicketService.getPublicComments(ticketId, username);
            internalNotes = technicianTicketService.getInternalNotes(ticketId, username);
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

    public void changeStatus() {
        resolveTicketId();
        if (selectedStatus == null) {
            addError("Select a status first.");
            return;
        }
        try {
            ChangeStatusRequest request = new ChangeStatusRequest();
            request.setStatus(selectedStatus);
            request.setComment(statusComment);
            technicianTicketService.changeStatus(ticketId, currentUsername(), request);
            selectedStatus = null;
            statusComment = null;
            load();
        } catch (TicketAccessException | TicketStateException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void resolve() {
        resolveTicketId();
        if (!StringUtils.hasText(resolutionDetailsInput)) {
            addError("Resolution details must not be blank.");
            return;
        }
        try {
            ResolveTicketRequest request = new ResolveTicketRequest();
            request.setResolutionDetails(resolutionDetailsInput);
            technicianTicketService.resolveTicket(ticketId, currentUsername(), request);
            resolutionDetailsInput = null;
            load();
        } catch (TicketAccessException | TicketStateException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void addInternalNote() {
        resolveTicketId();
        if (!StringUtils.hasText(newNote)) {
            addError("Note cannot be empty.");
            return;
        }
        try {
            InternalNoteRequest request = new InternalNoteRequest();
            request.setMessage(newNote);
            technicianTicketService.addInternalNote(ticketId, currentUsername(), request);
            newNote = null;
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void addPublicComment() {
        resolveTicketId();
        if (!StringUtils.hasText(newPublicComment)) {
            addError("Comment cannot be empty.");
            return;
        }
        try {
            InternalNoteRequest request = new InternalNoteRequest();
            request.setMessage(newPublicComment);
            technicianTicketService.addPublicComment(ticketId, currentUsername(), request);
            newPublicComment = null;
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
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

    public boolean isCanResolve() {
        ensureLoaded();
        return ticket != null
                && ("IN_PROGRESS".equals(ticket.getStatus())
                    || "WAITING_FOR_USER".equals(ticket.getStatus())
                    || "REOPENED".equals(ticket.getStatus()));
    }

    public TicketStatus getSelectedStatus() {
        return selectedStatus;
    }

    public void setSelectedStatus(TicketStatus selectedStatus) {
        this.selectedStatus = selectedStatus;
    }

    public String getStatusComment() {
        return statusComment;
    }

    public void setStatusComment(String statusComment) {
        this.statusComment = statusComment;
    }

    public String getResolutionDetailsInput() {
        return resolutionDetailsInput;
    }

    public void setResolutionDetailsInput(String resolutionDetailsInput) {
        this.resolutionDetailsInput = resolutionDetailsInput;
    }

    public String getNewNote() {
        return newNote;
    }

    public void setNewNote(String newNote) {
        this.newNote = newNote;
    }

    public String getNewPublicComment() {
        return newPublicComment;
    }

    public void setNewPublicComment(String newPublicComment) {
        this.newPublicComment = newPublicComment;
    }

    // Offered targets are intentionally narrow (the technician's actual working loop only) - the
    // backend (TechnicianTicketService.ALLOWED_STATUS_TRANSITIONS) is still the final authority on
    // which transition is valid for the ticket's current status.
    public TicketStatus[] getSelectableStatuses() {
        return new TicketStatus[] { TicketStatus.IN_PROGRESS, TicketStatus.WAITING_FOR_USER };
    }
}
