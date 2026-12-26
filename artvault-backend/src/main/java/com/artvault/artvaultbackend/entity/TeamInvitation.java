package com.artvault.artvaultbackend.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "artvault_team_invitations")
public class TeamInvitation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long teamId;
    @Column(nullable=false) public Long invitedUserId;
    @Column(nullable=false) public Long invitedByUserId;
    @Column(nullable=false, length=16) public String status = "PENDING";
    @Column(nullable=false, updatable=false) public LocalDateTime createdAt = LocalDateTime.now();
    public TeamInvitation() {}
    @PrePersist public void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }
}