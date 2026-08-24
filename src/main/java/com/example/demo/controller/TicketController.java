package com.example.demo.controller;

import com.example.demo.dto.AddCommentRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.TicketCreateRequest;
import com.example.demo.dto.TicketCreateResponse;
import com.example.demo.dto.TicketDetailsResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.dto.TicketStatisticsResponse;
import com.example.demo.dto.TicketSummaryResponse;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.service.TicketService;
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

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping
    public ResponseEntity<TicketCreateResponse> createTicket(@Valid @RequestBody TicketCreateRequest request,
                                                               Authentication authentication) {
        TicketCreateResponse response = ticketService.createTicket(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Every endpoint below resolves the caller from Authentication and, for a specific ticket,
    // enforces ownership in the service layer - never from a client-supplied userId/ticketId pair.

    @GetMapping("/my")
    public ResponseEntity<PagedResponse<TicketSummaryResponse>> getMyTickets(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) TicketStatus status,
            Authentication authentication) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ticketService.getMyTickets(authentication.getName(), status, pageable));
    }

    @GetMapping("/statistics")
    public ResponseEntity<TicketStatisticsResponse> getMyStatistics(Authentication authentication) {
        return ResponseEntity.ok(ticketService.getUserStatistics(authentication.getName()));
    }

    @GetMapping("/{ticketId}")
    public ResponseEntity<TicketDetailsResponse> getTicket(@PathVariable String ticketId,
                                                             Authentication authentication) {
        return ResponseEntity.ok(ticketService.getTicketDetails(ticketId, authentication.getName()));
    }

    @GetMapping("/{ticketId}/history")
    public ResponseEntity<List<TicketHistoryEntryResponse>> getHistory(@PathVariable String ticketId,
                                                                         Authentication authentication) {
        return ResponseEntity.ok(ticketService.getTicketHistory(ticketId, authentication.getName()));
    }

    @GetMapping("/{ticketId}/comments")
    public ResponseEntity<List<CommentResponse>> getComments(@PathVariable String ticketId,
                                                               Authentication authentication) {
        return ResponseEntity.ok(ticketService.getTicketComments(ticketId, authentication.getName()));
    }

    @PostMapping("/{ticketId}/comments")
    public ResponseEntity<CommentResponse> addComment(@PathVariable String ticketId,
                                                        @Valid @RequestBody AddCommentRequest request,
                                                        Authentication authentication) {
        CommentResponse response = ticketService.addComment(ticketId, authentication.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{ticketId}/confirm-resolution")
    public ResponseEntity<TicketDetailsResponse> confirmResolution(@PathVariable String ticketId,
                                                                     Authentication authentication) {
        return ResponseEntity.ok(ticketService.confirmResolution(ticketId, authentication.getName()));
    }

    @PostMapping("/{ticketId}/reopen")
    public ResponseEntity<TicketDetailsResponse> reopen(@PathVariable String ticketId,
                                                          Authentication authentication) {
        return ResponseEntity.ok(ticketService.reopenTicket(ticketId, authentication.getName()));
    }
}
