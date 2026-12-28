package com.artvault.artvaultbackend.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.artvault.artvaultbackend.entity.User;
import com.artvault.artvaultbackend.repository.UserRepository;
import com.artvault.artvaultbackend.service.ActivityService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(
    origins = {
        "http://localhost:5500",
        "http://127.0.0.1:5500",
        "https://artvault-gallery.netlify.app",
        "https://artvault.sripathiasish.workers.dev",
        "https://9hlzj8hp-5500.inc1.devtunnels.ms"
    },
    allowCredentials = "true"
)
public class LoginController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ActivityService activityService;

    public LoginController(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            ActivityService activityService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.activityService = activityService;
    }

    // USER LOGIN
    @PostMapping("/login")
    public Map<String, Object> login(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpSession session) {

        if (request == null ||
                request.identity() == null ||
                request.password() == null ||
                request.identity().isBlank() ||
                request.password().isBlank()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Username/email and password are required."
            );
        }

        String identity = request.identity().trim();

        User user = userRepository
            .findByUsernameIgnoreCaseOrEmailIgnoreCase(
                identity, identity
            )
            .orElse(null);

        if (user == null ||
                !passwordEncoder.matches(
                    request.password(),
                    user.getPasswordHash())) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid username/email or password."
            );
        }

        // Promote the verified owner account to the ADMIN dashboard role on successful login.
        if (com.artvault.artvaultbackend.service.AdminAuthorizationService.OWNER_EMAIL.equalsIgnoreCase(user.getEmail())
                && !"ADMIN".equals(user.getRole())) {
            user.setRole("ADMIN");
            userRepository.save(user);
        }

        // Prevent session fixation
        httpRequest.changeSessionId();

        // Store authenticated user details
        session.setAttribute("userId", user.getId());
        session.setAttribute("username", user.getUsername());

        // Record login activity
        activityService.logActivity(
            user.getId(),
            user.getUsername(),
            "USER_LOGIN",
            "User logged in successfully"
        );

        return Map.of(
            "message", "Login successful!",
            "username", user.getUsername(),
            "role", user.getRole()
        );
    }

    // Restore the authenticated account when the Android app is reopened.
    @GetMapping("/me")
    public Map<String, Object> currentUser(HttpSession session) {
        Object userId = session.getAttribute("userId");
        if (!(userId instanceof Long id)) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Please log in first."
            );
        }

        User user = userRepository.findById(id).orElseThrow(() ->
            new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "User account not found."
            )
        );

        return Map.of(
            "userId", user.getId(),
            "username", user.getUsername(),
            "role", user.getRole()
        );
    }

    // Invalidate the server-side session and its authentication cookie.
    @PostMapping("/logout")
    public Map<String, String> logout(HttpSession session, HttpServletResponse response) {
        session.invalidate();
        response.setHeader(
            "Set-Cookie",
            "JSESSIONID=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=None"
        );
        return Map.of("message", "Logged out successfully.");
    }

    // LOGIN REQUEST
    public record LoginRequest(
        String identity,
        String password
    ) {
    }
}