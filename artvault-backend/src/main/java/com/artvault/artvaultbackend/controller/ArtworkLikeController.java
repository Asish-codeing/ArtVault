package com.artvault.artvaultbackend.controller;

import com.artvault.artvaultbackend.service.ArtworkLikeService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/likes")
public class ArtworkLikeController {
    private final ArtworkLikeService service;

    public ArtworkLikeController(ArtworkLikeService service) {
        this.service = service;
    }

    @GetMapping("/{drawingId}")
    public ArtworkLikeService.LikeStatus status(@PathVariable Long drawingId, HttpSession session) {
        return service.getStatus(drawingId, requireUserId(session));
    }

    @PostMapping("/{drawingId}")
    public ArtworkLikeService.LikeStatus toggle(@PathVariable Long drawingId, HttpSession session) {
        return service.toggle(drawingId, requireUserId(session));
    }

    private Long requireUserId(HttpSession session) {
        Object userId = session.getAttribute("userId");
        if (!(userId instanceof Long id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in to like artwork.");
        }
        return id;
    }
}