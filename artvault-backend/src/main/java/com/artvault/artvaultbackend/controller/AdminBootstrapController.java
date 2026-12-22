package com.artvault.artvaultbackend.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.artvault.artvaultbackend.entity.User;
import com.artvault.artvaultbackend.repository.UserRepository;
import com.artvault.artvaultbackend.service.UserService;

/**
 * One-time owner bootstrap. This endpoint is disabled unless a strong
 * ARTVAULT_ADMIN_BOOTSTRAP_KEY is configured and no administrator exists.
 */
@RestController
@RequestMapping("/api/auth")
public class AdminBootstrapController {

    private final UserRepository userRepository;
    private final UserService userService;
    private final String bootstrapKey;

    public AdminBootstrapController(
            UserRepository userRepository,
            UserService userService,
            @Value("${ARTVAULT_ADMIN_BOOTSTRAP_KEY:}") String bootstrapKey) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.bootstrapKey = bootstrapKey == null ? "" : bootstrapKey;
    }

    @PostMapping("/bootstrap-admin")
    public Map<String, String> bootstrapAdmin(
            @RequestBody(required = false) BootstrapRequest request) {

        if (bootstrapKey.isBlank() || bootstrapKey.length() < 32) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Admin bootstrap is not enabled.");
        }

        if (userRepository.countByRole("ADMIN") > 0) {
            throw new ResponseStatusException(
                    HttpStatus.GONE, "An administrator is already configured.");
        }

        if (request == null || request.bootstrapKey() == null ||
                !MessageDigest.isEqual(
                        bootstrapKey.getBytes(StandardCharsets.UTF_8),
                        request.bootstrapKey().getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Invalid bootstrap key.");
        }

        User user = userService.registerUser(
                request.username(), request.email(), request.password());
        user.setRole("ADMIN");
        userRepository.save(user);

        return Map.of(
                "message", "Initial ArtVault administrator created successfully.",
                "username", user.getUsername(),
                "role", user.getRole());
    }

    public record BootstrapRequest(
            String username,
            String email,
            String password,
            String bootstrapKey) {
    }
}
