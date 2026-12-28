package com.artvault.artvaultbackend.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.artvault.artvaultbackend.entity.MembershipPaymentRequest;
import com.artvault.artvaultbackend.entity.MembershipSubscription;
import com.artvault.artvaultbackend.entity.User;
import com.artvault.artvaultbackend.service.AdminAuthorizationService;
import com.artvault.artvaultbackend.service.MembershipService;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/membership")
public class MembershipController {
    private final MembershipService membership;
    private final AdminAuthorizationService adminAuth;
    public MembershipController(MembershipService membership, AdminAuthorizationService adminAuth) {
        this.membership=membership; this.adminAuth=adminAuth;
    }

    @GetMapping("/me")
    public Map<String,Object> current(HttpSession session) {
        Long userId=requireUserId(session);
        MembershipSubscription s=membership.current(userId);
        if(s==null) return Map.of("active",false,"plan","YEARLY","price",new BigDecimal("20.00"));
        return Map.of("active",true,"plan",s.getPlan(),"price",new BigDecimal("20.00"),
                "startsAt",s.getStartsAt(),"expiresAt",s.getExpiresAt());
    }

    @PostMapping("/request")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> submit(@RequestBody(required=false) MembershipSubmission body,HttpSession session) {
        if(body==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"UPI transaction ID is required.");
        MembershipPaymentRequest r=membership.submit(requireUserId(session),body.transactionId());
        return Map.of("id",r.getId(),"status",r.getStatus(),"plan",r.getPlan(),"amount",r.getAmount(),"submittedAt",r.getSubmittedAt());
    }

    @GetMapping("/admin/requests")
    public List<MembershipRequestView> requests(HttpSession session) {
        adminAuth.requireAdmin(session);
        return membership.allRequests().stream().map(this::view).toList();
    }

    @PostMapping("/admin/{id}/approve")
    public MembershipRequestView approve(@PathVariable Long id,HttpSession session) {
        User admin=adminAuth.requireAdmin(session);
        return view(membership.review(id,admin.getId(),true));
    }

    @PostMapping("/admin/{id}/reject")
    public MembershipRequestView reject(@PathVariable Long id,HttpSession session) {
        User admin=adminAuth.requireAdmin(session);
        return view(membership.review(id,admin.getId(),false));
    }

    private Long requireUserId(HttpSession session) {
        Object id=session.getAttribute("userId");
        if(!(id instanceof Long)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please log in first.");
        return (Long)id;
    }
    private MembershipRequestView view(MembershipPaymentRequest r) {
        return new MembershipRequestView(r.getId(),r.getUserId(),r.getUsername(),r.getPlan(),r.getAmount(),
                r.getTransactionId(),r.getStatus(),r.getSubmittedAt(),r.getReviewedAt(),r.getReviewedByUserId());
    }
    public record MembershipSubmission(String transactionId) {}
    public record MembershipRequestView(Long id,Long userId,String username,String plan,BigDecimal amount,
            String transactionId,String status,LocalDateTime submittedAt,LocalDateTime reviewedAt,Long reviewedByUserId) {}
}