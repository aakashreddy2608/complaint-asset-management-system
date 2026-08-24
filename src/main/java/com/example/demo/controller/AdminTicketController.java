package com.example.demo.controller;

import com.example.demo.dto.CancelTicketRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.SupervisorTicketDetailsResponse;
import com.example.demo.dto.SupervisorTicketSummaryResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.service.AdminTicketService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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

// System-wide ticket visibility - unlike TicketController (own tickets) or
// SupervisorTicketController (department scope), no ownership/department check gates these
// reads. Write access is deliberately narrow: view + controlled cancellation only.
@RestController
@RequestMapping("/api/admin/tickets")
public class AdminTicketController {

    private final AdminTicketService adminTicketService;

    public AdminTicketController(AdminTicketService adminTicketService) {
        this.adminTicketService = adminTicketService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<SupervisorTicketSummaryResponse>> search(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String ticketId,
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(required = false) String categoryId) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(adminTicketService.search(ticketId, departmentId, status, priority, categoryId, pageable));
    }

    @GetMapping("/{ticketId}")
    public ResponseEntity<SupervisorTicketDetailsResponse> get(@PathVariable String ticketId) {
        return ResponseEntity.ok(adminTicketService.getTicketDetails(ticketId));
    }

    @GetMapping("/{ticketId}/history")
    public ResponseEntity<List<TicketHistoryEntryResponse>> history(@PathVariable String ticketId) {
        return ResponseEntity.ok(adminTicketService.getTicketHistory(ticketId));
    }

    @GetMapping("/{ticketId}/comments")
    public ResponseEntity<List<CommentResponse>> comments(@PathVariable String ticketId) {
        return ResponseEntity.ok(adminTicketService.getComments(ticketId, false));
    }

    @GetMapping("/{ticketId}/internal-notes")
    public ResponseEntity<List<CommentResponse>> internalNotes(@PathVariable String ticketId) {
        return ResponseEntity.ok(adminTicketService.getComments(ticketId, true));
    }

    @PostMapping("/{ticketId}/cancel")
    public ResponseEntity<SupervisorTicketDetailsResponse> cancel(@PathVariable String ticketId,
                                                                    @Valid @RequestBody CancelTicketRequest request,
                                                                    Authentication authentication) {
        return ResponseEntity.ok(adminTicketService.cancelTicket(ticketId, request, authentication.getName()));
    }
}
