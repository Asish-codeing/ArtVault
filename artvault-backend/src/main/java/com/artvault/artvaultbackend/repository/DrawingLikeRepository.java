package com.artvault.artvaultbackend.repository;

import com.artvault.artvaultbackend.entity.DrawingLike;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DrawingLikeRepository extends JpaRepository<DrawingLike, Long> {
    long countByDrawingId(Long drawingId);
    boolean existsByDrawingIdAndUserId(Long drawingId, Long userId);
    void deleteByDrawingIdAndUserId(Long drawingId, Long userId);
}
