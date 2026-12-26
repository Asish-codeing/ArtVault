package com.artvault.artvaultbackend.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "artvault_team_matches")
public class TeamMatch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long teamId;
    @Column(nullable=false, length=100) public String opponent;
    @Column(nullable=false, length=12) public String result;
    @Column(nullable=false) public Integer points = 0;
    @Column(nullable=false) public LocalDateTime playedAt = LocalDateTime.now();
    public TeamMatch() {}
    @PrePersist public void onCreate() { if (playedAt == null) playedAt = LocalDateTime.now(); }
}