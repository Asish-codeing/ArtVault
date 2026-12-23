package com.artvault.artvaultbackend.controller;

import com.artvault.artvaultbackend.entity.ChallengeCompletion;
import com.artvault.artvaultbackend.repository.ChallengeCompletionRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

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
    private static final Map<String, Integer> TASK_XP = Map.of(
        "explore-community", 25,
        "create-manga", 50,
        "publish-artwork", 50,
        "comment-artwork", 25,
        "view-artwork", 10,
        "publish-two-artworks", 40
    );

    private final ChallengeCompletionRepository repository;

    public ChallengeController(ChallengeCompletionRepository repository) {
        this.repository = repository;
    }

    public record CompleteRequest(String taskKey) {}

    @GetMapping("/me")
    public Map<String, Object> myProgress(HttpSession session) {
        Long userId = requireUserId(session);
        List<ChallengeCompletion> completed = repository.findByUserId(userId);
        int totalXp = completed.stream().mapToInt(ChallengeCompletion::getXpAwarded).sum();
        return Map.of("completedTaskKeys", completed.stream().map(ChallengeCompletion::getTaskKey).toList(),
                      "totalXp", totalXp);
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

        ChallengeCompletion completion = repository.findByUserIdAndTaskKey(userId, request.taskKey())
            .orElseGet(() -> repository.save(new ChallengeCompletion(
                userId, username, request.taskKey(), TASK_XP.get(request.taskKey())
            )));
        int totalXp = repository.findByUserId(userId).stream()
            .mapToInt(ChallengeCompletion::getXpAwarded).sum();
        return Map.of("taskKey", completion.getTaskKey(), "xpAwarded", completion.getXpAwarded(),
                      "totalXp", totalXp);
    }

    @GetMapping("/leaderboard")
    public List<Map<String, Object>> leaderboard(HttpSession session) {
        requireUserId(session);
        Map<Long, Map<String, Object>> totals = new HashMap<>();
        for (ChallengeCompletion item : repository.findAllByOrderByCompletedAtAsc()) {
            Map<String, Object> row = totals.computeIfAbsent(item.getUserId(), id -> {
                Map<String, Object> value = new HashMap<>();
                value.put("userId", id);
                value.put("username", item.getUsername());
                value.put("totalXp", 0);
                value.put("completedChallenges", 0);
                return value;
            });
            row.put("totalXp", (Integer) row.get("totalXp") + item.getXpAwarded());
            row.put("completedChallenges", (Integer) row.get("completedChallenges") + 1);
        }
        List<Map<String, Object>> result = new ArrayList<>(totals.values());
        result.sort((a, b) -> Integer.compare((Integer) b.get("totalXp"), (Integer) a.get("totalXp")));
        return result;
    }

    private Long requireUserId(HttpSession session) {
        Object value = session.getAttribute("userId");
        if (!(value instanceof Long userId) || userId <= 0) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first.");
        }
        return userId;
    }
}
