package com.example.demo.exception;

import com.example.demo.controller.AdminAssetController;
import com.example.demo.controller.AdminAuditController;
import com.example.demo.controller.AdminConfigController;
import com.example.demo.controller.AdminDashboardController;
import com.example.demo.controller.AdminMasterDataController;
import com.example.demo.controller.AdminTicketController;
import com.example.demo.controller.AdminUserController;
import com.example.demo.controller.SupervisorTicketController;
import com.example.demo.controller.TicketController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

// Scoped to these API controllers only so it can't silently swallow errors from controllers
// added in later phases with different error-response conventions. TicketValidationException/
// TicketAccessException/TicketStateException are intentionally reused across User/Supervisor/
// Admin controllers - their semantics (bad input / not found or unauthorized / invalid state)
// are generic, not ticket-specific, despite the class names predating the Admin module.
@RestControllerAdvice(assignableTypes = {
        TicketController.class, SupervisorTicketController.class,
        AdminUserController.class, AdminMasterDataController.class, AdminAssetController.class,
        AdminTicketController.class, AdminDashboardController.class, AdminAuditController.class,
        AdminConfigController.class})
public class TicketApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TicketApiExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(fe -> fieldErrors.put(fe.getField(), fe.getDefaultMessage()));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "Validation failed");
        body.put("errors", fieldErrors);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(TicketValidationException.class)
    public ResponseEntity<Map<String, Object>> handleTicketValidation(TicketValidationException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(TicketIdGenerationException.class)
    public ResponseEntity<Map<String, Object>> handleIdGeneration(TicketIdGenerationException ex) {
        log.error("Ticket ID generation failure", ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", "Unable to generate a ticket ID right now. Please try again."));
    }

    // Covers both "ticket does not exist" and "ticket exists but isn't owned by this user" -
    // TicketService always uses the same generic message for both, so this handler doesn't
    // need to (and must not) distinguish them either.
    @ExceptionHandler(TicketAccessException.class)
    public ResponseEntity<Map<String, Object>> handleAccess(TicketAccessException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(TicketStateException.class)
    public ResponseEntity<Map<String, Object>> handleState(TicketStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        log.error("Unexpected error while creating a ticket", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", "Something went wrong. Please try again later."));
    }
}
