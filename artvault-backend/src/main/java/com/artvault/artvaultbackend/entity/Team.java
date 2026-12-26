package com.artvault.artvaultbackend.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "artvault_teams", uniqueConstraints = @UniqueConstraint(name="uk_team_leader_user", columnNames={"leader_user_id"}))
public class Team {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable=false, length=60) public String name;
    @Column(length=500) public String description;
    @Column(name="leader_user_id", nullable=false) public Long leaderUserId;
    @Column(nullable=false, updatable=false) public LocalDateTime createdAt = LocalDateTime.now();
    public Team() {}
    @PrePersist public void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }
}