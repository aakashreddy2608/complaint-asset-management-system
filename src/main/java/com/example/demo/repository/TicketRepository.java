package com.example.demo.repository;

import com.example.demo.model.Ticket;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends MongoRepository<Ticket, String> {

    Optional<Ticket> findByTicketId(String ticketId);

    List<Ticket> findByUserId(String userId);

    Page<Ticket> findByUserId(String userId, Pageable pageable);

    Page<Ticket> findByUserIdAndStatus(String userId, TicketStatus status, Pageable pageable);

    List<Ticket> findByDepartmentId(String departmentId);

    Page<Ticket> findByDepartmentId(String departmentId, Pageable pageable);

    Page<Ticket> findByDepartmentIdAndStatus(String departmentId, TicketStatus status, Pageable pageable);

    // Bounded to one department's currently-open caseload (not the whole organization), used to
    // compute live SLA at-risk/breached counts for the supervisor dashboard without a background job.
    List<Ticket> findByDepartmentIdAndStatusIn(String departmentId, List<TicketStatus> statuses);

    List<Ticket> findByAssetId(String assetId);

    List<Ticket> findByStatus(TicketStatus status);

    // Used for the all-departments test-scope supervisor queue (see SupervisorTicketService) -
    // the same "no department filter" pattern findByDepartmentIdAndStatus already provides for a
    // single department, just system-wide.
    Page<Ticket> findByStatus(TicketStatus status, Pageable pageable);

    // Bounded to the whole system's currently-open caseload for the SLA monitoring scheduler
    // (see SlaSchedulerService) - the same "currently open" definition SlaService.OPEN_STATUSES
    // already establishes, just system-wide instead of one department's queue.
    List<Ticket> findByStatusIn(List<TicketStatus> statuses);

    List<Ticket> findByPriority(TicketPriority priority);

    List<Ticket> findByAssignedSupervisorId(String assignedSupervisorId);

    List<Ticket> findByAssignedTechnicianId(String assignedTechnicianId);

    Page<Ticket> findByAssignedTechnicianId(String assignedTechnicianId, Pageable pageable);

    Page<Ticket> findByAssignedTechnicianIdAndStatus(String assignedTechnicianId, TicketStatus status, Pageable pageable);
}
