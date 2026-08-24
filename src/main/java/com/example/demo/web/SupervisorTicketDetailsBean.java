package com.example.demo.web;

import com.example.demo.dto.AssignTicketRequest;
import com.example.demo.dto.ChangeCategoryRequest;
import com.example.demo.dto.ChangePriorityRequest;
import com.example.demo.dto.ChangeStatusRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.InternalNoteRequest;
import com.example.demo.dto.ResolveTicketRequest;
import com.example.demo.dto.SupervisorTicketDetailsResponse;
import com.example.demo.dto.TechnicianOptionResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketStateException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Category;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.service.SupervisorTicketService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;

// Request-scoped. ticketId is read directly off the raw request-parameter map (see
// resolveTicketId()) rather than relying solely on <f:viewParam> binding timing, because
// Mojarra applies <f:viewParam>/<f:event type="preRenderView"> right before RENDER_RESPONSE -
// for both GET and postback - which is too late for a commandButton's rendered="#{...}"
// attribute (evaluated during APPLY_REQUEST_VALUES while deciding whether to decode, and thus
// ever invoke, that button). See ticket-details.xhtml's hidden "ticketId" input field.
@Named
@RequestScoped
public class SupervisorTicketDetailsBean {

    @Inject
    private SupervisorTicketService supervisorTicketService;

    @Inject
    private CategoryRepository categoryRepository;

    private String ticketId;
    private SupervisorTicketDetailsResponse ticket;
    private List<TicketHistoryEntryResponse> history;
    private List<CommentResponse> publicComments;
    private List<CommentResponse> internalNotes;
    private List<TechnicianOptionResponse> technicians;
    private List<Category> categories;
    private boolean notFound;
    private boolean loaded;

    private String selectedTechnicianId;
    private TicketStatus selectedStatus;
    private TicketPriority selectedPriority;
    private String selectedCategoryId;
    private String resolutionDetailsInput;
    private String newNote;
    private String newPublicComment;
    private String statusComment;

    // Invoked unconditionally by <f:event type="preRenderView"> so rendering always reflects
    // the latest state (e.g. right after an action method has just changed the ticket).
    public void load() {
        loaded = true;
        if (!StringUtils.hasText(ticketId)) {
            notFound = true;
            return;
        }
        try {
            String username = currentUsername();
            ticket = supervisorTicketService.getTicketDetails(ticketId, username);
            history = supervisorTicketService.getTicketHistory(ticketId, username);
            publicComments = supervisorTicketService.getPublicComments(ticketId, username);
            internalNotes = supervisorTicketService.getInternalNotes(ticketId, username);
            technicians = supervisorTicketService.getTechnicians(username);
            categories = categoryRepository.findByActiveTrue();
            notFound = false;
        } catch (TicketAccessException | TicketValidationException ex) {
            notFound = true;
        }
    }

    // See class-level comment: resolves ticketId immediately off the raw request, not waiting
    // on JSF phase-based view-param binding.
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

    // Does NOT cache a result while ticketId is still unresolved, so an early call (e.g. from a
    // rendered="#{...}" check during decode) doesn't permanently poison notFound=true and cause
    // JSF to skip decoding an action button. The service layer is the real authority regardless.
    private void ensureLoaded() {
        resolveTicketId();
        if (!loaded && StringUtils.hasText(ticketId)) {
            load();
        }
    }

    public void assign() {
        resolveTicketId();
        if (!StringUtils.hasText(selectedTechnicianId)) {
            addError("Select a technician first.");
            return;
        }
        try {
            AssignTicketRequest request = new AssignTicketRequest();
            request.setTechnicianId(selectedTechnicianId);
            supervisorTicketService.assignTicket(ticketId, currentUsername(), request);
            selectedTechnicianId = null;
            load();
        } catch (TicketAccessException | TicketStateException | TicketValidationException ex) {
            addError(ex.getMessage());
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
            supervisorTicketService.changeStatus(ticketId, currentUsername(), request);
            selectedStatus = null;
            statusComment = null;
            load();
        } catch (TicketAccessException | TicketStateException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void changePriority() {
        resolveTicketId();
        if (selectedPriority == null) {
            addError("Select a priority first.");
            return;
        }
        try {
            ChangePriorityRequest request = new ChangePriorityRequest();
            request.setPriority(selectedPriority);
            supervisorTicketService.changePriority(ticketId, currentUsername(), request);
            selectedPriority = null;
            load();
        } catch (TicketAccessException | TicketStateException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void changeCategory() {
        resolveTicketId();
        if (!StringUtils.hasText(selectedCategoryId)) {
            addError("Select a category first.");
            return;
        }
        try {
            ChangeCategoryRequest request = new ChangeCategoryRequest();
            request.setCategoryId(selectedCategoryId);
            supervisorTicketService.changeCategory(ticketId, currentUsername(), request);
            selectedCategoryId = null;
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
            supervisorTicketService.resolveTicket(ticketId, currentUsername(), request);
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
            supervisorTicketService.addInternalNote(ticketId, currentUsername(), request);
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
            supervisorTicketService.addPublicComment(ticketId, currentUsername(), request);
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

    public List<TechnicianOptionResponse> getTechnicians() {
        ensureLoaded();
        return technicians;
    }

    public List<Category> getCategories() {
        ensureLoaded();
        return categories;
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

    public String getSelectedTechnicianId() {
        return selectedTechnicianId;
    }

    public void setSelectedTechnicianId(String selectedTechnicianId) {
        this.selectedTechnicianId = selectedTechnicianId;
    }

    public TicketStatus getSelectedStatus() {
        return selectedStatus;
    }

    public void setSelectedStatus(TicketStatus selectedStatus) {
        this.selectedStatus = selectedStatus;
    }

    public TicketPriority getSelectedPriority() {
        return selectedPriority;
    }

    public void setSelectedPriority(TicketPriority selectedPriority) {
        this.selectedPriority = selectedPriority;
    }

    public String getSelectedCategoryId() {
        return selectedCategoryId;
    }

    public void setSelectedCategoryId(String selectedCategoryId) {
        this.selectedCategoryId = selectedCategoryId;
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

    public String getStatusComment() {
        return statusComment;
    }

    public void setStatusComment(String statusComment) {
        this.statusComment = statusComment;
    }

    // Assignable/changeable-status target lists for the UI dropdowns. The backend is still the
    // authority on which transition is actually valid for the ticket's current status - this
    // just avoids offering RESOLVED/CLOSED/REOPENED (which have their own dedicated actions).
    public TicketStatus[] getSelectableStatuses() {
        return new TicketStatus[] {
                TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS, TicketStatus.WAITING_FOR_USER,
                TicketStatus.CANCELLED, TicketStatus.REJECTED
        };
    }

    public TicketPriority[] getPriorities() {
        return TicketPriority.values();
    }
}
