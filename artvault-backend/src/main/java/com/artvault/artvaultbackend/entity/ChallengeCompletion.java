package com.artvault.artvaultbackend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "artvault_challenge_completions",
       uniqueConstraints = @UniqueConstraint(columnNames = {"userId", "taskKey"}))
public class ChallengeCompletion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 30)
    private String username;

    @Column(nullable = false, length = 60)
    private String taskKey;

    @Column(nullable = false)
    private Integer xpAwarded;

    @Column(nullable = false, updatable = false)
    private LocalDateTime completedAt;

    protected ChallengeCompletion() {}

    public ChallengeCompletion(Long userId, String username, String taskKey, Integer xpAwarded) {
        this.userId = userId;
        this.username = username;
        this.taskKey = taskKey;
        this.xpAwarded = xpAwarded;
    }

    @PrePersist
    protected void onCreate() {
        if (completedAt == null) completedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getTaskKey() { return taskKey; }
    public Integer getXpAwarded() { return xpAwarded; }
    public LocalDateTime getCompletedAt() { return completedAt; }
}
