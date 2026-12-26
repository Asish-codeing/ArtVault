package com.artvault.artvaultbackend.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "artvault_team_activity")
public class TeamActivity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long teamId;
    @Column(nullable=false) public Long actorUserId;
    @Column(nullable=false, length=40) public String action;
    @Column(length=500) public String details;
    @Column(nullable=false, updatable=false) public LocalDateTime createdAt = LocalDateTime.now();
    public TeamActivity() {}
    @PrePersist public void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }
}