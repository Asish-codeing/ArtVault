package com.artvault.artvaultbackend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "artvault_likes", uniqueConstraints = @UniqueConstraint(
    name = "uk_artvault_like_drawing_user",
    columnNames = {"drawing_id", "user_id"}
))
public class ArtworkLike {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "drawing_id", nullable = false)
    private Long drawingId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    protected ArtworkLike() {}

    public ArtworkLike(Long drawingId, Long userId) {
        this.drawingId = drawingId;
        this.userId = userId;
    }

    public Long getId() { return id; }
    public Long getDrawingId() { return drawingId; }
    public Long getUserId() { return userId; }
}