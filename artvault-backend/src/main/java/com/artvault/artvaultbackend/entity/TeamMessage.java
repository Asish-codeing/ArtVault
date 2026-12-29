package com.artvault.artvaultbackend.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "artvault_team_messages")
public class TeamMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long teamId;
    @Column(nullable=false) public Long senderUserId;
    @Column(nullable=false, length=1000) public String body;
    @Column(nullable=false, length=40) public String channelKey = "general";
    @Column(name="parent_message_id") public Long parentMessageId;
    @Column(name="image_url", length=2048) public String imageUrl;
    @Column(name="cloudinary_public_id", length=255) public String cloudinaryPublicId;
    @Column(nullable=false, updatable=false) public LocalDateTime createdAt = LocalDateTime.now();
    public TeamMessage() {}
    @PrePersist public void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (channelKey == null || channelKey.isBlank()) channelKey = "general";
    }
}
