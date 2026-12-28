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
        .baseUrl("https://api.openai.com/v1")
        .build();

    @Value("${OPENAI_API_KEY:}")
    private String apiKey;

    @Value("${ARTVAULT_AI_MODEL:gpt-6.3-astra}")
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

        List<Map<String, String>> input = new ArrayList<>();
        input.add(Map.of(
            "role", "developer",
            "content", "You are " + botName + ", the friendly AI companion inside ArtVault, an anime art and manga creator community. "
                + "Be warm, helpful, concise, and honest. Help with drawing practice, manga storytelling, creative ideas, "
                + "ArtVault navigation, teams, and general questions. Never claim to perform actions in the app. "
                + "Do not ask for passwords, payment credentials, or secret keys."
        ));

        if (request.history() != null) {
            request.history().stream()
                .filter(item -> item != null && item.content() != null
                    && ( "user".equals(item.role()) || "assistant".equals(item.role()) ))
                .skip(Math.max(0, request.history().size() - 12))
                .forEach(item -> {
                    String text = item.content().trim();
                    if (!text.isEmpty() && text.length() <= 2000) {
                        input.add(Map.of("role", item.role(), "content", text));
                    }
                });
        }
        input.add(Map.of("role", "user", "content", message));

        try {
            JsonNode response = restClient.post()
                .uri("/responses")
                .header("Authorization", "Bearer " + apiKey)
                .body(Map.of("model", model, "input", input, "max_output_tokens", 700))
                .retrieve()
                .body(JsonNode.class);

            StringBuilder answer = new StringBuilder();
            JsonNode output = response == null ? null : response.path("output");
            if (output != null && output.isArray()) {
                for (JsonNode item : output) {
                    if (!"message".equals(item.path("type").asText())) continue;
                    JsonNode parts = item.path("content");
                    if (!parts.isArray()) continue;
                    for (JsonNode part : parts) {
                        if ("output_text".equals(part.path("type").asText())) {
                            if (!answer.isEmpty()) answer.append("\n");
                            answer.append(part.path("text").asText(""));
                        }
                    }
                }
            }
            if (answer.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI service returned an empty reply.");
            }
            return new ChatResponse(answer.toString());
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "The AI service is temporarily unavailable (HTTP " + ex.getStatusCode().value() + ")."
            );
        }
    }

    public record ChatRequest(String botName, String message, List<ChatMessage> history) {}
    public record ChatMessage(String role, String content) {}
    public record ChatResponse(String reply) {}
}
