package com.artvault.artvaultbackend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "artvault_team_message_reactions",
       uniqueConstraints = @UniqueConstraint(name = "uk_team_message_reaction", columnNames = {"message_id", "user_id", "emoji"}))
public class TeamMessageReaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "message_id", nullable = false) public Long messageId;
    @Column(name = "user_id", nullable = false) public Long userId;
    @Column(nullable = false, length = 8) public String emoji;
    public TeamMessageReaction() {}
}
