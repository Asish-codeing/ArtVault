package com.artvault.artvaultbackend.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.artvault.artvaultbackend.entity.PaymentRequest;
import com.artvault.artvaultbackend.entity.User;
import com.artvault.artvaultbackend.repository.PaymentRequestRepository;
import com.artvault.artvaultbackend.repository.UserRepository;

@Service
public class PaymentRequestService {

    private final PaymentRequestRepository paymentRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserService userService;
    private final ActivityService activityService;

    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[a-zA-Z0-9._]{3,30}$");

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public PaymentRequestService(
            PaymentRequestRepository paymentRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            UserService userService,
            ActivityService activityService) {

        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userService = userService;
        this.activityService = activityService;
    }

    // Submit a new ₹20 registration payment request
    @Transactional
    public PaymentRequest submitRequest(
            String username,
            String email,
            String password,
            String upiTransactionId) {

        if (username == null || email == null ||
                password == null || upiTransactionId == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "All fields are required."
            );
        }

        username = username.trim();
        email = email.trim().toLowerCase();
        upiTransactionId = upiTransactionId.trim();

        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid username."
            );
        }

        if (!EMAIL_PATTERN.matcher(email).matches()
                || email.length() > 254) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid email address."
            );
        }

        if (password.length() < 8
                || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
                || password.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must contain at least 8 characters and cannot exceed 72 UTF-8 bytes."
            );
        }

        if (upiTransactionId.length() < 5
                || upiTransactionId.length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please enter a valid UPI transaction ID."
            );
        }

        if (userRepository.existsByUsernameIgnoreCase(username)
                || userRepository.existsByEmailIgnoreCase(email)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Username or email already registered."
            );
        }

        if (paymentRepository.existsByUsernameIgnoreCaseAndStatus(
                username, "PENDING")
                || paymentRepository.existsByEmailIgnoreCaseAndStatus(
                email, "PENDING")) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A pending registration request already exists for this username or email."
            );
        }

        if (paymentRepository.existsByUpiTransactionIdIgnoreCase(
                upiTransactionId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This UPI transaction ID has already been submitted."
            );
        }

        PaymentRequest request = new PaymentRequest();

        request.setUsername(username);
        request.setEmail(email);
        request.setPasswordHash(passwordEncoder.encode(password));
        request.setUpiTransactionId(upiTransactionId);
        request.setAmount(new BigDecimal("20.00"));
        request.setStatus("PENDING");

        return paymentRepository.save(request);
    }

    // Get all payment requests for the admin
    public List<PaymentRequest> getAllRequests() {
        return paymentRepository.findAllByOrderBySubmittedAtDesc();
    }

    // Approve a payment after manually verifying it in FamApp
    @Transactional
    public User approveRequest(Long requestId) {

        PaymentRequest request = paymentRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment request not found."
                ));

        if (!"PENDING".equals(request.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This payment request has already been processed."
            );
        }

        User user = userService.registerUserWithPasswordHash(
                request.getUsername(),
                request.getEmail(),
                request.getPasswordHash()
        );

        request.setStatus("APPROVED");

        // Remove the stored password hash after account creation
        request.setPasswordHash("");

        paymentRepository.save(request);

        activityService.logActivity(
                user.getId(),
                user.getUsername(),
                "USER_REGISTERED",
                "Registration approved after ₹20 payment verification."
        );

        return user;
    }

    // Reject a payment request
    @Transactional
    public PaymentRequest rejectRequest(Long requestId) {

        PaymentRequest request = paymentRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment request not found."
                ));

        if (!"PENDING".equals(request.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This payment request has already been processed."
            );
        }

        request.setStatus("REJECTED");

        // Remove the stored password hash after rejection
        request.setPasswordHash("");

        return paymentRepository.save(request);
    }
}