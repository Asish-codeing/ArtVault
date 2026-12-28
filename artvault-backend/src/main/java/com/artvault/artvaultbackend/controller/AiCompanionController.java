package com.artvault.artvaultbackend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/companion")
public class AiCompanionController {

    private final RestClient restClient = RestClient.builder()
        .baseUrl("https://generativelanguage.googleapis.com")
        .build();

    @Value("${GEMINI_API_KEY:}")
    private String apiKey;

    @Value("${ARTVAULT_AI_MODEL:gemini-3.8-flash}")
    private String model;

    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest request, HttpSession session) {
        if (!(session.getAttribute("userId") instanceof Long)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in to chat.");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The AI companion is not configured yet. Please try again later."
            );
        }
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a message.");
        }
        String message = request.message().trim();
        if (message.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Messages must be 2,000 characters or fewer.");
        }

        String botName = request.botName() == null || request.botName().isBlank()
            ? "ArtVault Companion"
            : request.botName().trim().substring(0, Math.min(request.botName().trim().length(), 32));

        String instructions = "You are " + botName
            + ", the friendly AI companion inside ArtVault, an anime art and manga creator community. "
            + "Be warm, helpful, concise, and honest. Help with drawing practice, manga storytelling, creative ideas, "
            + "ArtVault navigation, teams, and general questions. Never claim to perform actions in the app. "
            + "Do not ask for passwords, payment credentials, or secret keys.";

        List<Map<String, Object>> contents = new ArrayList<>();
        if (request.history() != null) {
            request.history().stream()
                .filter(item -> item != null && item.content() != null
                    && ("user".equals(item.role()) || "assistant".equals(item.role())))
                .skip(Math.max(0, request.history().size() - 12))
                .forEach(item -> {
                    String text = item.content().trim();
                    if (!text.isEmpty() && text.length() <= 2000) {
                        contents.add(Map.of(
                            "role", "assistant".equals(item.role()) ? "model" : "user",
                            "parts", List.of(Map.of("text", text))
                        ));
                    }
                });
        }
        contents.add(Map.of("role", "user", "parts", List.of(Map.of("text", message))));

        Map<String, Object> payload = Map.of(
            "systemInstruction", Map.of("parts", List.of(Map.of("text", instructions))),
            "contents", contents,
            "generationConfig", Map.of("maxOutputTokens", 700)
        );

        try {
            JsonNode response = null;
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    response = restClient.post()
                        .uri("/v1beta/models/{model}:generateContent", model)
                        .header("x-goog-api-key", apiKey)
                        .body(payload)
                        .retrieve()
                        .body(JsonNode.class);
                    break;
                } catch (RestClientResponseException ex) {
                    int upstreamStatus = ex.getStatusCode().value();
                    boolean temporary = upstreamStatus == 429 || upstreamStatus == 503 || upstreamStatus == 504;
                    if (!temporary || attempt == 3) {
                        throw new ResponseStatusException(
                            HttpStatus.BAD_GATEWAY,
                            temporary
                                ? "The AI companion is busy right now. Please try again in a minute."
                                : "The AI service could not complete that request. Please try again later."
                        );
                    }
                    try {
                        Thread.sleep(800L * attempt);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new ResponseStatusException(
                            HttpStatus.SERVICE_UNAVAILABLE,
                            "The AI request was interrupted. Please try again."
                        );
                    }
                }
            }

            StringBuilder answer = new StringBuilder();
            JsonNode parts = response == null ? null
                : response.path("candidates").path(0).path("content").path("parts");
            if (parts != null && parts.isArray()) {
                for (JsonNode part : parts) {
                    String text = part.path("text").asText("");
                    if (!text.isBlank()) {
                        if (!answer.isEmpty()) answer.append("\n");
                        answer.append(text);
                    }
                }
            }
            if (answer.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI service returned an empty reply.");
            }
            return new ChatResponse(answer.toString());
        }
    }

    public record ChatRequest(String botName, String message, List<ChatMessage> history) {}
    public record ChatMessage(String role, String content) {}
    public record ChatResponse(String reply) {}
}
