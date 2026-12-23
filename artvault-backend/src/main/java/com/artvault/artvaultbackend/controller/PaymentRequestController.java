
package com.artvault.artvaultbackend.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.artvault.artvaultbackend.entity.PaymentRequest;
import com.artvault.artvaultbackend.entity.User;
import com.artvault.artvaultbackend.service.AdminAuthorizationService;
import com.artvault.artvaultbackend.service.PaymentRequestService;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/payments")
public class PaymentRequestController {

    private final PaymentRequestService paymentService;
    private final AdminAuthorizationService adminAuthorizationService;

    public PaymentRequestController(
            PaymentRequestService paymentService,
            AdminAuthorizationService adminAuthorizationService) {

        this.paymentService = paymentService;
        this.adminAuthorizationService = adminAuthorizationService;
    }

    // PUBLIC: Submit registration payment request
    @PostMapping("/request")
    public ResponseEntity<PaymentResponse> submitRequest(
            @RequestBody(required = false) PaymentSubmission request) {

        if (request == null) {
            return ResponseEntity.badRequest().build();
        }

        PaymentRequest saved = paymentService.submitRequest(
                request.username(),
                request.email(),
                request.password(),
                request.upiTransactionId()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toResponse(saved));
    }

    // ADMIN ONLY: View all payment requests
    @GetMapping("/admin/requests")
    public ResponseEntity<List<PaymentResponse>> getAllRequests(
            HttpSession session) {

        adminAuthorizationService.requireAdmin(session);

        List<PaymentResponse> responses =
                paymentService.getAllRequests()
                        .stream()
                        .limit(3)
                        .map(this::toResponse)
                        .toList();

        return ResponseEntity.ok(responses);
    }

    // ADMIN ONLY: Approve payment and create account
    @PostMapping("/admin/{id}/approve")
    public ResponseEntity<ApprovalResponse> approveRequest(
            @PathVariable Long id,
            HttpSession session) {

        adminAuthorizationService.requireAdmin(session);

        User user = paymentService.approveRequest(id);

        return ResponseEntity.ok(
                new ApprovalResponse(
                        "Payment approved and account created successfully.",
                        user.getId(),
                        user.getUsername()
                )
        );
    }

    // ADMIN ONLY: Reject payment request
    @PostMapping("/admin/{id}/reject")
    public ResponseEntity<PaymentResponse> rejectRequest(
            @PathVariable Long id,
            HttpSession session) {

        adminAuthorizationService.requireAdmin(session);

        PaymentRequest rejected = paymentService.rejectRequest(id);

        return ResponseEntity.ok(toResponse(rejected));
    }

    private PaymentResponse toResponse(PaymentRequest request) {

        return new PaymentResponse(
                request.getId(),
                request.getUsername(),
                request.getEmail(),
                request.getAmount(),
                request.getUpiTransactionId(),
                request.getStatus(),
                request.getSubmittedAt()
        );
    }

    public record PaymentSubmission(
            String username,
            String email,
            String password,
            String upiTransactionId) {
    }

    public record PaymentResponse(
            Long id,
            String username,
            String email,
            BigDecimal amount,
            String upiTransactionId,
            String status,
            LocalDateTime submittedAt) {
    }

    public record ApprovalResponse(
            String message,
            Long userId,
            String username) {
    }
}
