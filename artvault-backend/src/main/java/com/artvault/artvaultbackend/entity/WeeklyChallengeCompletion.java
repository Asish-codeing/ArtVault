package com.artvault.artvaultbackend.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "artvault_weekly_challenge_completions",
       uniqueConstraints = @UniqueConstraint(columnNames = {"userId", "taskKey", "weekStart"}))
public class WeeklyChallengeCompletion {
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

    @Column(nullable = false)
    private LocalDate weekStart;

    @Column(nullable = false, updatable = false)
    private LocalDateTime completedAt;

    protected WeeklyChallengeCompletion() {}

    public WeeklyChallengeCompletion(Long userId, String username, String taskKey, Integer xpAwarded, LocalDate weekStart) {
        this.userId = userId;
        this.username = username;
        this.taskKey = taskKey;
        this.xpAwarded = xpAwarded;
        this.weekStart = weekStart;
    }

    @PrePersist
    protected void onCreate() {
        if (completedAt == null) completedAt = LocalDateTime.now();
    }

    public Long getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getTaskKey() { return taskKey; }
    public Integer getXpAwarded() { return xpAwarded; }
    public LocalDate getWeekStart() { return weekStart; }
}