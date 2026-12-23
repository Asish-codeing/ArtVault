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

    /**
     * Free registration is intentionally disabled. Accounts are created only
     * after an administrator approves a ₹20 payment request submitted through
     * POST /api/payments/request.
     */
    @PostMapping("/register")
    public Map<String, Object> register(
            @RequestBody(required = false) RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpSession session) {

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Free registration is disabled. Submit the ₹20 payment request at /api/payments/request and wait for admin approval."
        );
    }

    public record RegisterRequest(String username, String email, String password) {}
}
