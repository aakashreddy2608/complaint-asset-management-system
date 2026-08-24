package com.example.demo.controller;

import com.example.demo.dto.AssignTicketRequest;
import com.example.demo.dto.ChangeCategoryRequest;
import com.example.demo.dto.ChangePriorityRequest;
import com.example.demo.dto.ChangeStatusRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.InternalNoteRequest;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.ResolveTicketRequest;
import com.example.demo.dto.SupervisorStatisticsResponse;
import com.example.demo.dto.SupervisorTicketDetailsResponse;
import com.example.demo.dto.SupervisorTicketSummaryResponse;
import com.example.demo.dto.TechnicianOptionResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.service.SupervisorTicketService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// URL-level access is additionally restricted to ROLE_SUPERVISOR in SecurityConfig
// (/api/supervisor/**); SupervisorTicketService also re-checks the role itself as defense in
// depth. Every endpoint resolves the caller from Authentication and, for a specific ticket,
// enforces department scope in the service layer - never from a client-supplied departmentId.
@RestController
@RequestMapping("/api/supervisor/tickets")
public class SupervisorTicketController {

    private final SupervisorTicketService supervisorTicketService;

    public SupervisorTicketController(SupervisorTicketService supervisorTicketService) {
        this.supervisorTicketService = supervisorTicketService;
    }

    @GetMapping("/department")
    public ResponseEntity<PagedResponse<SupervisorTicketSummaryResponse>> getDepartmentTickets(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) TicketStatus status,
            Authentication authentication) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(supervisorTicketService.getDepartmentTickets(authentication.getName(), status, pageable));
    }

    @GetMapping("/statistics")
    public ResponseEntity<SupervisorStatisticsResponse> getStatistics(Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.getDepartmentStatistics(authentication.getName()));
    }

    @GetMapping("/technicians")
    public ResponseEntity<List<TechnicianOptionResponse>> getTechnicians(Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.getTechnicians(authentication.getName()));
    }

    @GetMapping("/{ticketId}")
    public ResponseEntity<SupervisorTicketDetailsResponse> getTicket(@PathVariable String ticketId,
                                                                       Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.getTicketDetails(ticketId, authentication.getName()));
    }

    @GetMapping("/{ticketId}/history")
    public ResponseEntity<List<TicketHistoryEntryResponse>> getHistory(@PathVariable String ticketId,
                                                                         Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.getTicketHistory(ticketId, authentication.getName()));
    }

    @GetMapping("/{ticketId}/comments")
    public ResponseEntity<List<CommentResponse>> getComments(@PathVariable String ticketId,
                                                               Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.getPublicComments(ticketId, authentication.getName()));
    }

    @GetMapping("/{ticketId}/internal-notes")
    public ResponseEntity<List<CommentResponse>> getInternalNotes(@PathVariable String ticketId,
                                                                    Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.getInternalNotes(ticketId, authentication.getName()));
    }

    @PostMapping("/{ticketId}/internal-notes")
    public ResponseEntity<CommentResponse> addInternalNote(@PathVariable String ticketId,
                                                             @Valid @RequestBody InternalNoteRequest request,
                                                             Authentication authentication) {
        CommentResponse response = supervisorTicketService.addInternalNote(ticketId, authentication.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{ticketId}/assign")
    public ResponseEntity<SupervisorTicketDetailsResponse> assign(@PathVariable String ticketId,
                                                                    @Valid @RequestBody AssignTicketRequest request,
                                                                    Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.assignTicket(ticketId, authentication.getName(), request));
    }

    @PostMapping("/{ticketId}/status")
    public ResponseEntity<SupervisorTicketDetailsResponse> changeStatus(@PathVariable String ticketId,
                                                                          @Valid @RequestBody ChangeStatusRequest request,
                                                                          Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.changeStatus(ticketId, authentication.getName(), request));
    }

    @PostMapping("/{ticketId}/priority")
    public ResponseEntity<SupervisorTicketDetailsResponse> changePriority(@PathVariable String ticketId,
                                                                            @Valid @RequestBody ChangePriorityRequest request,
                                                                            Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.changePriority(ticketId, authentication.getName(), request));
    }

    @PostMapping("/{ticketId}/category")
    public ResponseEntity<SupervisorTicketDetailsResponse> changeCategory(@PathVariable String ticketId,
                                                                            @Valid @RequestBody ChangeCategoryRequest request,
                                                                            Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.changeCategory(ticketId, authentication.getName(), request));
    }

    @PostMapping("/{ticketId}/resolve")
    public ResponseEntity<SupervisorTicketDetailsResponse> resolve(@PathVariable String ticketId,
                                                                     @Valid @RequestBody ResolveTicketRequest request,
                                                                     Authentication authentication) {
        return ResponseEntity.ok(supervisorTicketService.resolveTicket(ticketId, authentication.getName(), request));
    }
}
