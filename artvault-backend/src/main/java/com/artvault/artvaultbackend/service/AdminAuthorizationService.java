package com.artvault.artvaultbackend.service;

import com.artvault.artvaultbackend.entity.User;
import com.artvault.artvaultbackend.repository.UserRepository;

import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminAuthorizationService {

    public static final String OWNER_EMAIL = "sripathiasish@gmail.com";

    private final UserRepository userRepository;

    public AdminAuthorizationService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // Verify that the currently logged-in user is the single protected owner account.
    public User requireOwner(HttpSession session) {
        Object userId = session.getAttribute("userId");
        if (!(userId instanceof Long)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first.");
        }
        User user = userRepository.findById((Long) userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User account not found."));
        if (!OWNER_EMAIL.equalsIgnoreCase(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the ArtVault owner can manage account roles and deletions.");
        }
        return user;
    }

    public boolean isOwner(User user) {
        return user != null && OWNER_EMAIL.equalsIgnoreCase(user.getEmail());
    }

    // Verify that the currently logged-in user is an admin or the protected owner.
    public User requireAdmin(HttpSession session) {

        Object userId = session.getAttribute("userId");

        if (!(userId instanceof Long)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in first."
            );
        }

        User user = userRepository.findById((Long) userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User account not found."
                ));

        if (!"ADMIN".equals(user.getRole()) && !isOwner(user)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Admin access required."
            );
        }

        return user;
    }
}