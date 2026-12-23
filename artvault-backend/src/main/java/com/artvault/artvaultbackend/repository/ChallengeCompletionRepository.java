package com.artvault.artvaultbackend.repository;

import com.artvault.artvaultbackend.entity.ChallengeCompletion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ChallengeCompletionRepository extends JpaRepository<ChallengeCompletion, Long> {
    Optional<ChallengeCompletion> findByUserIdAndTaskKey(Long userId, String taskKey);
    List<ChallengeCompletion> findAllByOrderByCompletedAtAsc();
    List<ChallengeCompletion> findByUserId(Long userId);
}
