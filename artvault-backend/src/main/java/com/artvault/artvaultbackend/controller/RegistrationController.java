package com.artvault.artvaultbackend.controller;

import java.util.Map;

import com.artvault.artvaultbackend.entity.User;
import com.artvault.artvaultbackend.service.ActivityService;
import com.artvault.artvaultbackend.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class RegistrationController {

    private final UserService userService;
    private final ActivityService activityService;

    public RegistrationController(UserService userService, ActivityService activityService) {
        this.userService = userService;
        this.activityService = activityService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> register(
            @RequestBody(required = false) RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpSession session) {

        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration details are required.");
        }

        User user = userService.registerUser(request.username(), request.email(), request.password());

        // Establish a normal authenticated session immediately after successful registration.
        httpRequest.changeSessionId();
        session.setAttribute("userId", user.getId());
        session.setAttribute("username", user.getUsername());

        activityService.logActivity(
                user.getId(),
                user.getUsername(),
                "USER_REGISTERED",
                "Account created using free registration."
        );

        return Map.of(
                "message", "Your free Art Vault account is ready!",
                "username", user.getUsername(),
                "role", user.getRole(),
                "userId", user.getId()
        );
    }

    public record RegisterRequest(String username, String email, String password) {}
}
