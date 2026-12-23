package com.artvault.artvaultbackend.controller;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Authenticated server-side Gemini proxy. The API key is read only from the
 * Render environment and is never returned to the Android client.
 */
@RestController
@RequestMapping("/api/ai")
public class AiStudioController {

    private static final int MAX_PROMPT_LENGTH = 3000;
    private static final int MAX_IMAGE_BASE64_LENGTH = 8 * 1024 * 1024;
    private static final int DAILY_LIMIT = 20;

    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();
    private final ConcurrentHashMap<String, Usage> usageByUser = new ConcurrentHashMap<>();

    public AiStudioController(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @PostMapping("/generate")
    public AiResponse generate(@RequestBody(required = false) AiRequest request,
                               HttpSession session) {
        Object userId = session.getAttribute("userId");
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in to use ArtVault AI Studio.");
        }
        if (request == null || request.mode() == null || request.prompt() == null
                || request.prompt().isBlank() || request.prompt().length() > MAX_PROMPT_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A prompt of 1–3000 characters is required.");
        }

        String mode = request.mode().trim().toUpperCase();
        boolean imageMode = switch (mode) {
            case "SKETCH_TO_ANIME", "CHARACTER_CREATOR", "AI_COLORING" -> true;
            case "MANGA_ASSISTANT" -> false;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported AI Studio mode.");
        };

        String image = request.imageBase64();
        if ((mode.equals("SKETCH_TO_ANIME") || mode.equals("AI_COLORING")) && (image == null || image.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an image for this AI tool.");
        }
        if (image != null && image.length() > MAX_IMAGE_BASE64_LENGTH) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image is too large. Please use an image under 6 MB.");
        }

        enforceDailyLimit(String.valueOf(userId));

        String apiKey = System.getenv("GEMINI_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "ArtVault AI is not configured yet. The administrator must add GEMINI_API_KEY to the backend environment.");
        }

        String model = imageMode
                ? System.getenv().getOrDefault("GEMINI_IMAGE_MODEL", "gemini-3.1-flash-image")
                : System.getenv().getOrDefault("GEMINI_TEXT_MODEL", "gemini-3.8-flash");

        String instruction = instructionFor(mode, request.prompt());
        try {
            var input = mapper.createArrayNode();
            input.add(mapper.createObjectNode()
                    .put("type", "text")
                    .put("text", instruction));
            if (image != null && !image.isBlank()) {
                String mime = request.mimeType() == null ? "image/jpeg" : request.mimeType();
                if (!mime.equals("image/jpeg") && !mime.equals("image/png") && !mime.equals("image/webp")) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPG, PNG and WEBP images are supported.");
                }
                input.add(mapper.createObjectNode()
                        .put("type", "image")
                        .put("data", image)
                        .put("mime_type", mime));
            }

            var body = mapper.createObjectNode();
            body.put("model", model);
            body.set("input", input);
            body.put("store", false);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/interactions"))
                    .timeout(Duration.ofSeconds(120))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = http.send(httpRequest,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                // Do not return the upstream URL or API key to the client.
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Gemini could not complete this request (HTTP " + response.statusCode() + "). Try again later.");
            }

            JsonNode root = mapper.readTree(response.body());
            StringBuilder text = new StringBuilder();
            String imageOutput = null;
            String outputMime = "image/png";
            JsonNode outputImage = root.path("output_image");
            if (outputImage.hasNonNull("data")) {
                imageOutput = outputImage.path("data").asText();
                outputMime = outputImage.path("mime_type").asText("image/png");
            }
            JsonNode steps = root.path("steps");
            if (steps.isArray()) {
                for (JsonNode step : steps) {
                    JsonNode content = step.path("content");
                    if (content.isArray()) {
                        for (JsonNode part : content) {
                            String type = part.path("type").asText();
                            if ("text".equals(type) && part.hasNonNull("text")) {
                                text.append(part.path("text").asText());
                            } else if ("image".equals(type) && part.hasNonNull("data")) {
                                imageOutput = part.path("data").asText();
                                outputMime = part.path("mime_type").asText("image/png");
                            }
                        }
                    }
                }
            }
            if (text.isEmpty() && root.hasNonNull("output_text")) {
                text.append(root.path("output_text").asText());
            }
            if (imageMode && imageOutput == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "The AI model returned no image. Please try a clearer prompt.");
            }
            return new AiResponse(text.toString(), imageOutput, outputMime);
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "ArtVault AI is temporarily unavailable. Please try again.");
        }
    }

    private void enforceDailyLimit(String userId) {
        long today = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toEpochDay();
        Usage usage = usageByUser.compute(userId, (key, old) ->
                old == null || old.day() != today ? new Usage(today, 0) : old);
        if (usage.count() >= DAILY_LIMIT) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Daily ArtVault AI limit reached (20 requests). Try again tomorrow.");
        }
        usageByUser.put(userId, new Usage(today, usage.count() + 1));
    }

    private String instructionFor(String mode, String prompt) {
        return switch (mode) {
            case "SKETCH_TO_ANIME" -> "Transform the supplied rough sketch into polished anime-style line art. Preserve the original pose, composition and key design details. " + prompt;
            case "CHARACTER_CREATOR" -> "Create an original anime character illustration from this description. Show a clear full-body character design with readable clothing and facial details. " + prompt;
            case "AI_COLORING" -> "Color the supplied manga line art. Preserve the original ink lines, panel composition and all outlines; add clean, professional anime colors and restrained shading. " + prompt;
            default -> "You are ArtVault's manga writing assistant. Help with original story structure, panel direction, dialogue, backgrounds and manga effects. Be specific and organize the answer clearly. " + prompt;
        };
    }

    public record AiRequest(String mode, String prompt, String imageBase64, String mimeType) {}
    public record AiResponse(String text, String imageBase64, String mimeType) {}
    private record Usage(long day, int count) {}
}
