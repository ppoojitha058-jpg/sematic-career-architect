package com.career.architect.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_progress")
public class UserProgress {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private Long userId;
    private Integer readinessScore; // 0-100
    private Integer interviewsCompleted;
    private Integer skillsMastered;
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Integer getReadinessScore() { return readinessScore; }
    public void setReadinessScore(Integer readinessScore) { this.readinessScore = readinessScore; }
    public Integer getInterviewsCompleted() { return interviewsCompleted; }
    public void setInterviewsCompleted(Integer interviewsCompleted) { this.interviewsCompleted = interviewsCompleted; }
    public Integer getSkillsMastered() { return skillsMastered; }
    public void setSkillsMastered(Integer skillsMastered) { this.skillsMastered = skillsMastered; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
