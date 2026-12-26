package com.artvault.artvaultbackend.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "artvault_team_members", uniqueConstraints = @UniqueConstraint(name="uk_team_member_user", columnNames={"userId"}))
public class TeamMember {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long teamId;
    @Column(nullable=false) public Long userId;
    @Column(nullable=false, updatable=false) public LocalDateTime joinedAt = LocalDateTime.now();
    public TeamMember() {}
    @PrePersist public void onCreate() { if (joinedAt == null) joinedAt = LocalDateTime.now(); }
}