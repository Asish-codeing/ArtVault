package com.artvault.artvaultbackend.repository;

import com.artvault.artvaultbackend.entity.WeeklyChallengeCompletion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WeeklyChallengeCompletionRepository extends JpaRepository<WeeklyChallengeCompletion, Long> {
    Optional<WeeklyChallengeCompletion> findByUserIdAndTaskKeyAndWeekStart(Long userId, String taskKey, LocalDate weekStart);
    List<WeeklyChallengeCompletion> findByUserIdAndWeekStart(Long userId, LocalDate weekStart);
    List<WeeklyChallengeCompletion> findAllByOrderByCompletedAtAsc();
}