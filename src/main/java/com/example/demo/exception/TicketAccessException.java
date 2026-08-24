package com.example.demo.exception;

// Thrown both when a ticket truly does not exist and when it exists but is not owned by the
// requesting user - callers must use the same generic message for both cases so a user cannot
// probe for the existence of another user's ticket.
public class TicketAccessException extends RuntimeException {

    public TicketAccessException(String message) {
        super(message);
    }
}
