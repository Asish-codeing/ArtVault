package com.artvault.artvaultbackend.repository;

import com.artvault.artvaultbackend.entity.ArtworkLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ArtworkLikeRepository extends JpaRepository<ArtworkLike, Long> {
    Optional<ArtworkLike> findByDrawingIdAndUserId(Long drawingId, Long userId);
    long countByDrawingId(Long drawingId);
}