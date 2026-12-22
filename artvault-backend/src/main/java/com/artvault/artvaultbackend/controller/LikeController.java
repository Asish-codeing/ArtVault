package com.artvault.artvaultbackend.controller;

import com.artvault.artvaultbackend.entity.DrawingLike;
import com.artvault.artvaultbackend.repository.DrawingLikeRepository;
import com.artvault.artvaultbackend.repository.DrawingRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

@RestController
@RequestMapping("/api/likes")
public class LikeController {
    private final DrawingLikeRepository likes;
    private final DrawingRepository drawings;

    public LikeController(DrawingLikeRepository likes, DrawingRepository drawings) {
        this.likes = likes;
        this.drawings = drawings;
    }

    private Long requireUser(HttpSession session) {
        Object id = session.getAttribute("userId");
        if (!(id instanceof Long userId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first.");
        }
        return userId;
    }

    @GetMapping("/{drawingId}")
    public Map<String, Object> status(@PathVariable Long drawingId, HttpSession session) {
        Long userId = requireUser(session);
        if (!drawings.existsById(drawingId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Drawing not found.");
        }
        return Map.of("count", likes.countByDrawingId(drawingId),
                      "liked", likes.existsByDrawingIdAndUserId(drawingId, userId));
    }

    @PostMapping("/{drawingId}")
    public Map<String, Object> toggle(@PathVariable Long drawingId, HttpSession session) {
        Long userId = requireUser(session);
        if (!drawings.existsById(drawingId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Drawing not found.");
        }
        boolean liked;
        if (likes.existsByDrawingIdAndUserId(drawingId, userId)) {
            likes.deleteByDrawingIdAndUserId(drawingId, userId);
            liked = false;
        } else {
            DrawingLike like = new DrawingLike();
            like.setDrawingId(drawingId);
            like.setUserId(userId);
            likes.save(like);
            liked = true;
        }
        return Map.of("count", likes.countByDrawingId(drawingId), "liked", liked);
    }
}
