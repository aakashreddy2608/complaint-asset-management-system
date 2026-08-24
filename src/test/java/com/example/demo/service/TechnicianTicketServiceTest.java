package com.example.demo.service;

import com.example.demo.dto.AssignTicketRequest;
import com.example.demo.dto.ChangeStatusRequest;
import com.example.demo.dto.InternalNoteRequest;
import com.example.demo.dto.ResolveTicketRequest;
import com.example.demo.dto.SupervisorTicketDetailsResponse;
import com.example.demo.dto.TicketCreateRequest;
import com.example.demo.dto.TicketCreateResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Department;
import com.example.demo.model.Ticket;
import com.example.demo.model.User;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.TicketRepository;
import com.example.demo.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the Technician module's core security invariant - a technician may only read/act on
 * tickets assigned to THEIR OWN user id, enforced server-side by
 * {@link TechnicianTicketService#requireOwnedTicket} - plus the narrowed status-transition
 * workflow and that assignment/resolution still flow through the existing shared
 * NotificationService (no duplicate notification logic introduced). Uses the real dev seed
 * accounts (dev.user, dev.supervisor, dev.technician, tech2 - both IT department) rather than
 * creating new ones.
 */
@SpringBootTest
@ActiveProfiles("dev")
class TechnicianTicketServiceTest {

    @Autowired
    private TicketService ticketService;

    @Autowired
    private TechnicianTicketService technicianTicketService;

    @Autowired
    private SupervisorTicketService supervisorTicketService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void technicianCanSeeOwnAssignedTicketButNotAnothersTicket() {
        String ticketAId = createAndAssign("dev.technician", "Technician A ownership test");
        String ticketBId = createAndAssign("tech2", "Technician B ownership test");

        assertThat(technicianTicketService.getTicketDetails(ticketAId, "dev.technician").getTicketId())
                .isEqualTo(ticketAId);

        assertThatThrownBy(() -> technicianTicketService.getTicketDetails(ticketBId, "dev.technician"))
                .isInstanceOf(TicketAccessException.class);
    }

    @Test
    void technicianCanMoveAssignedTicketThroughWorkflowAndResolveIt() {
        String ticketId = createAndAssign("dev.technician", "Technician workflow test");

        ChangeStatusRequest toInProgress = new ChangeStatusRequest();
        toInProgress.setStatus(TicketStatus.IN_PROGRESS);
        SupervisorTicketDetailsResponse afterInProgress =
                technicianTicketService.changeStatus(ticketId, "dev.technician", toInProgress);
        assertThat(afterInProgress.getStatus()).isEqualTo("IN_PROGRESS");

        InternalNoteRequest note = new InternalNoteRequest();
        note.setMessage("Diagnostics indicate a driver conflict.");
        technicianTicketService.addInternalNote(ticketId, "dev.technician", note);
        assertThat(technicianTicketService.getInternalNotes(ticketId, "dev.technician")).hasSize(1);

        InternalNoteRequest comment = new InternalNoteRequest();
        comment.setMessage("We are actively troubleshooting your issue.");
        technicianTicketService.addPublicComment(ticketId, "dev.technician", comment);
        assertThat(technicianTicketService.getPublicComments(ticketId, "dev.technician")).hasSize(1);

        ResolveTicketRequest resolve = new ResolveTicketRequest();
        resolve.setResolutionDetails("Driver reinstalled; issue confirmed fixed.");
        SupervisorTicketDetailsResponse resolved =
                technicianTicketService.resolveTicket(ticketId, "dev.technician", resolve);
        assertThat(resolved.getStatus()).isEqualTo("RESOLVED");
        assertThat(resolved.getResolutionDetails()).isEqualTo("Driver reinstalled; issue confirmed fixed.");
    }

    @Test
    void technicianCannotSkipDirectlyToResolvedOrCancelViaChangeStatus() {
        String ticketId = createAndAssign("dev.technician", "Technician invalid transition test");

        ChangeStatusRequest toResolved = new ChangeStatusRequest();
        toResolved.setStatus(TicketStatus.RESOLVED);
        assertThatThrownBy(() -> technicianTicketService.changeStatus(ticketId, "dev.technician", toResolved))
                .isInstanceOf(TicketValidationException.class);

        ChangeStatusRequest toCancelled = new ChangeStatusRequest();
        toCancelled.setStatus(TicketStatus.CANCELLED);
        assertThatThrownBy(() -> technicianTicketService.changeStatus(ticketId, "dev.technician", toCancelled))
                .isInstanceOf(TicketValidationException.class);
    }

    @Test
    void assigningAndResolvingTicketReusesExistingNotificationService() {
        Department department = departmentRepository.findByDepartmentCode("IT")
                .orElseThrow(() -> new IllegalStateException("dev seed data missing IT department"));

        TicketCreateRequest request = new TicketCreateRequest();
        request.setDepartmentId(department.getId());
        request.setCategoryId(firstActiveCategoryId());
        request.setPriority(TicketPriority.LOW);
        request.setTitle("Technician notification test");
        request.setDescription("Created by TechnicianTicketServiceTest to verify notifications.");
        TicketCreateResponse created = ticketService.createTicket(request, "dev.user");

        User technician = userRepository.findByUsername("dev.technician")
                .orElseThrow(() -> new IllegalStateException("dev seed data missing dev.technician"));
        int notifsBeforeAssign = notificationService.getForUser(technician.getId()).size();

        AssignTicketRequest assign = new AssignTicketRequest();
        assign.setTechnicianId(technician.getId());
        supervisorTicketService.assignTicket(created.getTicketId(), "dev.supervisor", assign);

        assertThat(notificationService.getForUser(technician.getId()).size()).isGreaterThan(notifsBeforeAssign);

        User user = userRepository.findByUsername("dev.user")
                .orElseThrow(() -> new IllegalStateException("dev seed data missing dev.user"));
        int userNotifsBeforeResolve = notificationService.getForUser(user.getId()).size();

        ChangeStatusRequest toInProgress = new ChangeStatusRequest();
        toInProgress.setStatus(TicketStatus.IN_PROGRESS);
        technicianTicketService.changeStatus(created.getTicketId(), "dev.technician", toInProgress);

        ResolveTicketRequest resolve = new ResolveTicketRequest();
        resolve.setResolutionDetails("Fixed and verified.");
        technicianTicketService.resolveTicket(created.getTicketId(), "dev.technician", resolve);

        assertThat(notificationService.getForUser(user.getId()).size()).isGreaterThan(userNotifsBeforeResolve);
    }

    private String createAndAssign(String technicianUsername, String title) {
        Department department = departmentRepository.findByDepartmentCode("IT")
                .orElseThrow(() -> new IllegalStateException("dev seed data missing IT department"));

        TicketCreateRequest request = new TicketCreateRequest();
        request.setDepartmentId(department.getId());
        request.setCategoryId(firstActiveCategoryId());
        request.setPriority(TicketPriority.LOW);
        request.setTitle(title);
        request.setDescription("Created by TechnicianTicketServiceTest.");

        TicketCreateResponse created = ticketService.createTicket(request, "dev.user");

        User technician = userRepository.findByUsername(technicianUsername)
                .orElseThrow(() -> new IllegalStateException("dev seed data missing " + technicianUsername));

        Ticket ticket = ticketRepository.findByTicketId(created.getTicketId())
                .orElseThrow(() -> new IllegalStateException("ticket not persisted"));
        ticket.setAssignedTechnicianId(technician.getId());
        ticket.setStatus(TicketStatus.ASSIGNED);
        ticketRepository.save(ticket);

        return created.getTicketId();
    }

    private String firstActiveCategoryId() {
        return categoryRepository.findByCode("HARDWARE")
                .orElseThrow(() -> new IllegalStateException("dev seed data missing HARDWARE category"))
                .getId();
    }
}
