package com.artvault.artvaultbackend.service;

import com.artvault.artvaultbackend.entity.ArtworkLike;
import com.artvault.artvaultbackend.repository.ArtworkLikeRepository;
import com.artvault.artvaultbackend.repository.DrawingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ArtworkLikeService {
    private final ArtworkLikeRepository likes;
    private final DrawingRepository drawings;

    public ArtworkLikeService(ArtworkLikeRepository likes, DrawingRepository drawings) {
        this.likes = likes;
        this.drawings = drawings;
    }

    @Transactional(readOnly = true)
    public LikeStatus getStatus(Long drawingId, Long userId) {
        requireDrawing(drawingId);
        return new LikeStatus(likes.countByDrawingId(drawingId),
            likes.findByDrawingIdAndUserId(drawingId, userId).isPresent());
    }

    @Transactional
    public LikeStatus toggle(Long drawingId, Long userId) {
        requireDrawing(drawingId);
        var existing = likes.findByDrawingIdAndUserId(drawingId, userId);
        if (existing.isPresent()) {
            likes.delete(existing.get());
        } else {
            likes.save(new ArtworkLike(drawingId, userId));
        }
        return new LikeStatus(likes.countByDrawingId(drawingId),
            likes.findByDrawingIdAndUserId(drawingId, userId).isPresent());
    }

    private void requireDrawing(Long drawingId) {
        if (!drawings.existsById(drawingId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Artwork not found.");
        }
    }

    public record LikeStatus(long count, boolean liked) {}
}