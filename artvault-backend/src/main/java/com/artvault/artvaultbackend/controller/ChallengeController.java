package com.artvault.artvaultbackend.controller;

import com.artvault.artvaultbackend.entity.ChallengeCompletion;
import com.artvault.artvaultbackend.entity.WeeklyChallengeCompletion;
import com.artvault.artvaultbackend.repository.ChallengeCompletionRepository;
import com.artvault.artvaultbackend.repository.WeeklyChallengeCompletionRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@RestController
@RequestMapping("/api/challenges")
@CrossOrigin(origins = {
    "http://localhost:5500",
    "http://127.0.0.1:5500",
    "https://artvault-gallery.netlify.app",
    "https://artvault.sripathiasish.workers.dev"
}, allowCredentials = "true")
public class ChallengeController {
    private static final ZoneId ART_VAULT_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Map<String, Integer> TASK_XP = Map.of(
        "explore-community", 25,
        "create-manga", 50,
        "publish-artwork", 50,
        "comment-artwork", 25,
        "view-artwork", 10,
        "publish-two-artworks", 40
    );

    private final ChallengeCompletionRepository legacyRepository;
    private final WeeklyChallengeCompletionRepository weeklyRepository;

    public ChallengeController(
            ChallengeCompletionRepository legacyRepository,
            WeeklyChallengeCompletionRepository weeklyRepository) {
        this.legacyRepository = legacyRepository;
        this.weeklyRepository = weeklyRepository;
    }

    public record CompleteRequest(String taskKey) {}

    @GetMapping("/me")
    public Map<String, Object> myProgress(HttpSession session) {
        Long userId = requireUserId(session);
        LocalDate weekStart = currentWeekStart();
        List<WeeklyChallengeCompletion> weekly = weeklyRepository.findByUserIdAndWeekStart(userId, weekStart);
        int weeklyXp = weekly.stream().mapToInt(WeeklyChallengeCompletion::getXpAwarded).sum();
        int lifetimeXp = legacyRepository.findByUserId(userId).stream()
            .mapToInt(ChallengeCompletion::getXpAwarded).sum()
            + weeklyRepository.findAll().stream()
                .filter(item -> item.getUserId().equals(userId))
                .mapToInt(WeeklyChallengeCompletion::getXpAwarded).sum();

        return Map.of(
            "completedTaskKeys", weekly.stream().map(WeeklyChallengeCompletion::getTaskKey).toList(),
            "weeklyXp", weeklyXp,
            "lifetimeXp", lifetimeXp,
            "totalXp", lifetimeXp,
            "weekStart", weekStart.toString()
        );
    }

    @PostMapping("/complete")
    @Transactional
    public Map<String, Object> complete(@RequestBody CompleteRequest request, HttpSession session) {
        Long userId = requireUserId(session);
        Object name = session.getAttribute("username");
        if (!(name instanceof String username) || username.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in again.");
        }
        if (request == null || request.taskKey() == null || !TASK_XP.containsKey(request.taskKey())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown challenge.");
        }

        LocalDate weekStart = currentWeekStart();
        Optional<WeeklyChallengeCompletion> existing =
            weeklyRepository.findByUserIdAndTaskKeyAndWeekStart(userId, request.taskKey(), weekStart);
        WeeklyChallengeCompletion completion = existing.orElseGet(() ->
            weeklyRepository.save(new WeeklyChallengeCompletion(
                userId, username, request.taskKey(), TASK_XP.get(request.taskKey()), weekStart
            ))
        );

        List<WeeklyChallengeCompletion> weekly = weeklyRepository.findByUserIdAndWeekStart(userId, weekStart);
        int weeklyXp = weekly.stream().mapToInt(WeeklyChallengeCompletion::getXpAwarded).sum();
        int lifetimeXp = legacyRepository.findByUserId(userId).stream()
            .mapToInt(ChallengeCompletion::getXpAwarded).sum()
            + weeklyRepository.findAll().stream()
                .filter(item -> item.getUserId().equals(userId))
                .mapToInt(WeeklyChallengeCompletion::getXpAwarded).sum();

        return Map.of(
            "taskKey", completion.getTaskKey(),
            "xpAwarded", existing.isPresent() ? 0 : completion.getXpAwarded(),
            "weeklyXp", weeklyXp,
            "lifetimeXp", lifetimeXp,
            "totalXp", lifetimeXp
        );
    }

    @GetMapping("/leaderboard")
    public List<Map<String, Object>> leaderboard(HttpSession session) {
        requireUserId(session);
        Map<Long, Map<String, Object>> totals = new HashMap<>();

        for (ChallengeCompletion item : legacyRepository.findAllByOrderByCompletedAtAsc()) {
            addToLeaderboard(totals, item.getUserId(), item.getUsername(), item.getXpAwarded());
        }
        for (WeeklyChallengeCompletion item : weeklyRepository.findAllByOrderByCompletedAtAsc()) {
            addToLeaderboard(totals, item.getUserId(), item.getUsername(), item.getXpAwarded());
        }

        List<Map<String, Object>> result = new ArrayList<>(totals.values());
        result.sort((a, b) -> Integer.compare((Integer) b.get("totalXp"), (Integer) a.get("totalXp")));
        return result;
    }

    private void addToLeaderboard(Map<Long, Map<String, Object>> totals, Long userId, String username, Integer xp) {
        Map<String, Object> row = totals.computeIfAbsent(userId, id -> {
            Map<String, Object> value = new HashMap<>();
            value.put("userId", id);
            value.put("username", username);
            value.put("totalXp", 0);
            value.put("completedChallenges", 0);
            return value;
        });
        row.put("totalXp", (Integer) row.get("totalXp") + xp);
        row.put("completedChallenges", (Integer) row.get("completedChallenges") + 1);
    }

    private LocalDate currentWeekStart() {
        return LocalDate.now(ART_VAULT_ZONE).with(DayOfWeek.MONDAY);
    }

    private Long requireUserId(HttpSession session) {
        Object value = session.getAttribute("userId");
        if (!(value instanceof Long userId) || userId <= 0) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first.");
        }
        return userId;
    }
}
