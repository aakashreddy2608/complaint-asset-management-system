package com.example.demo.dto;

import java.time.Instant;

public class CommentResponse {

    private final String id;
    private final String authorName;
    private final String authorRole;
    private final String message;
    private final Instant createdAt;

    public CommentResponse(String id, String authorName, String authorRole, String message, Instant createdAt) {
        this.id = id;
        this.authorName = authorName;
        this.authorRole = authorRole;
        this.message = message;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getAuthorName() {
        return authorName;
    }

    public String getAuthorRole() {
        return authorRole;
    }

    public String getMessage() {
        return message;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
