package com.example.demo.service;

import com.example.demo.dto.TicketCreateRequest;
import com.example.demo.dto.TicketCreateResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.model.Department;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.repository.DepartmentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies ticket creation and, critically, that ownership is enforced server-side: the ticket's
 * actual owner ("dev.user") can read it back, but a different authenticated user ("dev.supervisor",
 * a real account, not the ticket's owner) is rejected with the same generic TicketAccessException
 * used for a nonexistent ticket - matching TicketService.requireOwnedTicket's documented intent of
 * not letting response differences reveal another user's ticket.
 */
@SpringBootTest
@ActiveProfiles("dev")
class TicketOwnershipTest {

    @Autowired
    private TicketService ticketService;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Test
    void createdTicketHasWellFormedIdAndIsOwnerReadable() {
        TicketCreateResponse created = createSampleTicket();

        assertThat(created.getTicketId()).matches("^HD-\\d{4}-\\d{6}$");
        assertThat(ticketService.getTicketDetails(created.getTicketId(), "dev.user").getTicketId())
                .isEqualTo(created.getTicketId());
    }

    @Test
    void anotherUserCannotReadSomeoneElsesTicket() {
        TicketCreateResponse created = createSampleTicket();

        assertThatThrownBy(() -> ticketService.getTicketDetails(created.getTicketId(), "dev.supervisor"))
                .isInstanceOf(TicketAccessException.class);
    }

    private TicketCreateResponse createSampleTicket() {
        Department department = departmentRepository.findByDepartmentCode("IT")
                .orElseThrow(() -> new IllegalStateException("dev seed data missing IT department"));

        TicketCreateRequest request = new TicketCreateRequest();
        request.setDepartmentId(department.getId());
        request.setCategoryId(firstActiveCategoryId());
        request.setPriority(TicketPriority.LOW);
        request.setTitle("Automated test ticket - ownership check");
        request.setDescription("Created by TicketOwnershipTest to verify ownership enforcement.");

        return ticketService.createTicket(request, "dev.user");
    }

    @Autowired
    private com.example.demo.repository.CategoryRepository categoryRepository;

    private String firstActiveCategoryId() {
        return categoryRepository.findByCode("HARDWARE")
                .orElseThrow(() -> new IllegalStateException("dev seed data missing HARDWARE category"))
                .getId();
    }
}
