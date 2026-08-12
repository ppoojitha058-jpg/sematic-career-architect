package com.career.architect.entity;

import java.time.LocalDateTime;

public class InterviewMessage {
    private String role; // "ai" or "user"
    private String content;
    private LocalDateTime timestamp;

    public InterviewMessage() {
        this.timestamp = LocalDateTime.now();
    }

    public InterviewMessage(String role, String content) {
        this.role = role;
        this.content = content;
        this.timestamp = LocalDateTime.now();
    }

    // Getters and Setters
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
}
