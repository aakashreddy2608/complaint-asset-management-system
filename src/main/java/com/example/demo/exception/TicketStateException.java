package com.example.demo.exception;

// Thrown when a requested action is not valid for the ticket's current status (e.g. confirming
// resolution on a ticket that isn't RESOLVED, or reopening a ticket that isn't RESOLVED/CLOSED).
public class TicketStateException extends RuntimeException {

    public TicketStateException(String message) {
        super(message);
    }
}
