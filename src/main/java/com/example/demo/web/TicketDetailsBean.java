package com.example.demo.web;

import com.example.demo.dto.AddCommentRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.TicketDetailsResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketStateException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.service.TicketService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;

// Request-scoped; ticketId round-trips across postbacks via <f:viewParam>, restored during
// RESTORE_VIEW (before decode). Ticket data itself is loaded lazily on first access (see
// ensureLoaded()) rather than only from <f:event type="preRenderView">: the action buttons'
// rendered="#{...canConfirmResolution}" etc. are evaluated during APPLY_REQUEST_VALUES, which
// runs BEFORE preRenderView - on a postback, a fresh bean whose data only loaded at
// preRenderView would see rendered=false at decode time and silently never invoke the action.
@Named
@RequestScoped
public class TicketDetailsBean {

    @Inject
    private TicketService ticketService;

    private String ticketId;
    private TicketDetailsResponse ticket;
    private List<TicketHistoryEntryResponse> history;
    private List<CommentResponse> comments;
    private String newComment;
    private boolean notFound;
    private boolean loaded;

    // Invoked unconditionally by <f:event type="preRenderView"> so rendering always reflects
    // the latest state (e.g. right after an action method has just changed the ticket's
    // status). A blank ticketId here means the page was genuinely requested with no/invalid
    // ticket id, so it is treated as a real not-found outcome.
    public void load() {
        loaded = true;
        if (!StringUtils.hasText(ticketId)) {
            notFound = true;
            return;
        }
        try {
            String username = currentUsername();
            ticket = ticketService.getTicketDetails(ticketId, username);
            history = ticketService.getTicketHistory(ticketId, username);
            comments = ticketService.getTicketComments(ticketId, username);
            notFound = false;
        } catch (TicketAccessException | TicketValidationException ex) {
            // Same generic outcome whether the ticket doesn't exist or belongs to someone else.
            notFound = true;
        }
    }

    // <f:viewParam> binding (and <f:event type="preRenderView">) is only applied by Mojarra
    // right before RENDER_RESPONSE - for BOTH GET and postback requests. That is too late for
    // a commandButton's rendered="#{...}" attribute, which is evaluated during
    // APPLY_REQUEST_VALUES while deciding whether to decode (and thus ever invoke the action
    // for) that button and its subtree. To make ticketId available immediately - before any
    // JSF phase timing matters - it is also submitted as a plain (non-JSF) hidden field named
    // "ticketId" and read directly off the raw request parameter map here.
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

    // Deliberately does NOT cache a result while ticketId is still unresolved, so an early call
    // doesn't permanently poison notFound=true and cause JSF to skip decoding (and thus never
    // invoke) an action button nested under a rendered="#{not ...notFound}" wrapper. The
    // service layer is the real authority on ownership/existence regardless of what the UI
    // decided to render.
    private void ensureLoaded() {
        resolveTicketId();
        if (!loaded && StringUtils.hasText(ticketId)) {
            load();
        }
    }

    public void addComment() {
        resolveTicketId();
        if (!StringUtils.hasText(newComment)) {
            addError("Comment cannot be empty.");
            return;
        }
        try {
            AddCommentRequest request = new AddCommentRequest();
            request.setMessage(newComment);
            ticketService.addComment(ticketId, currentUsername(), request);
            newComment = null;
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void confirmResolution() {
        resolveTicketId();
        try {
            ticketService.confirmResolution(ticketId, currentUsername());
            load();
        } catch (TicketAccessException | TicketStateException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void reopen() {
        resolveTicketId();
        try {
            ticketService.reopenTicket(ticketId, currentUsername());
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

    public TicketDetailsResponse getTicket() {
        ensureLoaded();
        return ticket;
    }

    public List<TicketHistoryEntryResponse> getHistory() {
        ensureLoaded();
        return history;
    }

    public List<CommentResponse> getComments() {
        ensureLoaded();
        return comments;
    }

    public String getNewComment() {
        return newComment;
    }

    public void setNewComment(String newComment) {
        this.newComment = newComment;
    }

    public boolean isNotFound() {
        ensureLoaded();
        return notFound;
    }

    public boolean isCanConfirmResolution() {
        ensureLoaded();
        return ticket != null && "RESOLVED".equals(ticket.getStatus());
    }

    public boolean isCanReopen() {
        ensureLoaded();
        return ticket != null && ("RESOLVED".equals(ticket.getStatus()) || "CLOSED".equals(ticket.getStatus()));
    }
}
