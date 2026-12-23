package com.artvault.artvaultbackend.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.artvault.artvaultbackend.entity.TournamentRegistration;
import com.artvault.artvaultbackend.repository.TournamentRegistrationRepository;
import com.artvault.artvaultbackend.service.AdminAuthorizationService;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/tournaments/freefire")
public class FreeFireTournamentController {
    private static final Logger log = LoggerFactory.getLogger(FreeFireTournamentController.class);

    private final TournamentRegistrationRepository repository;
    private final AdminAuthorizationService adminAuth;
    private final JavaMailSender mailSender;

    public FreeFireTournamentController(TournamentRegistrationRepository repository,
                                        AdminAuthorizationService adminAuth,
                                        JavaMailSender mailSender) {
        this.repository = repository;
        this.adminAuth = adminAuth;
        this.mailSender = mailSender;
    }

    @PostMapping("/register")
    public RegistrationResponse register(@RequestBody(required = false) RegistrationRequest r) {
        if (r == null || blank(r.leaderGameName()) || blank(r.leaderEmail())
                || blank(r.memberTwoId()) || blank(r.memberThreeId())
                || blank(r.memberFourId()) || blank(r.upiTransactionId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "All four player details and UPI transaction ID are required.");
        }

        String email = r.leaderEmail().trim().toLowerCase();
        if (!Pattern.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", email)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid team leader Gmail address.");
        }
        if (!email.endsWith("@gmail.com")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Team leader must provide a Gmail address.");
        }

        String[] ids = {r.memberTwoId().trim(), r.memberThreeId().trim(), r.memberFourId().trim()};
        if (ids[0].equalsIgnoreCase(ids[1]) || ids[0].equalsIgnoreCase(ids[2])
                || ids[1].equalsIgnoreCase(ids[2])) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The three member Free Fire IDs must be different.");
        }

        String tx = r.upiTransactionId().trim();
        if (tx.length() < 5 || tx.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid UPI transaction reference.");
        }
        if (repository.findAll().stream().anyMatch(x -> x.getUpiTransactionId().equalsIgnoreCase(tx))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This UPI transaction reference was already submitted.");
        }

        TournamentRegistration saved = new TournamentRegistration();
        saved.setLeaderGameName(r.leaderGameName().trim());
        saved.setLeaderEmail(email);
        saved.setMemberTwoId(ids[0]);
        saved.setMemberThreeId(ids[1]);
        saved.setMemberFourId(ids[2]);
        saved.setUpiTransactionId(tx);
        saved.setAmount(new BigDecimal("120.00"));
        saved.setStatus("PENDING");
        return response(repository.save(saved));
    }

    @GetMapping("/admin/registrations")
    public List<RegistrationResponse> list(HttpSession session) {
        adminAuth.requireAdmin(session);
        return repository.findAllByOrderBySubmittedAtDesc().stream().map(this::response).toList();
    }

    @PostMapping("/admin/{id}/approve")
    public RegistrationResponse approve(@PathVariable Long id, HttpSession session) {
        adminAuth.requireAdmin(session);
        TournamentRegistration t = find(id);
        if (!"PENDING".equals(t.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration already processed.");
        }

        t.setStatus("APPROVED");
        t = repository.save(t);

        // Approval is durable even if SMTP is temporarily unavailable. Admins can retry below.
        sendApprovalEmail(t);
        return response(t);
    }

    /**
     * Retry confirmation delivery for an already-approved registration.
     * This prevents a failed SMTP attempt from permanently blocking the email.
     */
    @PostMapping("/admin/{id}/resend-confirmation")
    public RegistrationResponse resendConfirmation(@PathVariable Long id, HttpSession session) {
        adminAuth.requireAdmin(session);
        TournamentRegistration t = find(id);
        if (!"APPROVED".equals(t.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only approved tournament registrations can receive a confirmation email.");
        }
        sendApprovalEmail(t);
        return response(t);
    }

    @PostMapping("/admin/{id}/reject")
    public RegistrationResponse reject(@PathVariable Long id, HttpSession session) {
        adminAuth.requireAdmin(session);
        TournamentRegistration t = find(id);
        if (!"PENDING".equals(t.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration already processed.");
        }
        t.setStatus("REJECTED");
        return response(repository.save(t));
    }

    private void sendApprovalEmail(TournamentRegistration t) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(t.getLeaderEmail());
        message.setSubject("ArtVault Free Fire Tournament — Team Approved");
        message.setText("Congratulations! Your ArtVault Free Fire tournament team has been approved.\n\n"
                + "Team leader: " + t.getLeaderGameName() + "\n"
                + "Player 2 ID: " + t.getMemberTwoId() + "\n"
                + "Player 3 ID: " + t.getMemberThreeId() + "\n"
                + "Player 4 ID: " + t.getMemberFourId() + "\n"
                + "Payment verified: ₹120\n\n"
                + "Keep this email as your registration confirmation. — ArtVault");

        try {
            mailSender.send(message);
            // SMTP acceptance is logged; it does not guarantee inbox delivery.
            log.info("Free Fire approval email accepted by SMTP for registration id={}", t.getId());
        } catch (Exception e) {
            log.error("Free Fire approval email failed for registration id={}: {}",
                    t.getId(), e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Team approval is saved, but the confirmation email could not be sent. "
                    + "Check SMTP settings and use Resend confirmation after fixing them.");
        }
    }

    private TournamentRegistration find(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament registration not found."));
    }

    private RegistrationResponse response(TournamentRegistration t) {
        return new RegistrationResponse(t.getId(), t.getLeaderGameName(), t.getLeaderEmail(),
                t.getMemberTwoId(), t.getMemberThreeId(), t.getMemberFourId(),
                t.getAmount(), t.getUpiTransactionId(), t.getStatus(), t.getSubmittedAt());
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }

    public record RegistrationRequest(String leaderGameName, String leaderEmail,
                                      String memberTwoId, String memberThreeId,
                                      String memberFourId, String upiTransactionId) {}

    public record RegistrationResponse(Long id, String leaderGameName, String leaderEmail,
                                       String memberTwoId, String memberThreeId, String memberFourId,
                                       BigDecimal amount, String upiTransactionId,
                                       String status, LocalDateTime submittedAt) {}
}
