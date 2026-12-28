package com.artvault.artvaultbackend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.artvault.artvaultbackend.entity.MembershipPaymentRequest;
import com.artvault.artvaultbackend.entity.MembershipSubscription;
import com.artvault.artvaultbackend.entity.User;
import com.artvault.artvaultbackend.repository.MembershipPaymentRequestRepository;
import com.artvault.artvaultbackend.repository.MembershipSubscriptionRepository;
import com.artvault.artvaultbackend.repository.UserRepository;

@Service
public class MembershipService {
    public static final BigDecimal YEARLY_PRICE = new BigDecimal("20.00");
    private static final Pattern TRANSACTION_ID = Pattern.compile("^[A-Za-z0-9._/-]{5,100}$");
    private final MembershipPaymentRequestRepository requests;
    private final MembershipSubscriptionRepository subscriptions;
    private final UserRepository users;

    public MembershipService(MembershipPaymentRequestRepository requests,
            MembershipSubscriptionRepository subscriptions, UserRepository users) {
        this.requests=requests; this.subscriptions=subscriptions; this.users=users;
    }

    @Transactional
    public MembershipPaymentRequest submit(Long userId, String rawTransactionId) {
        User user=users.findById(userId).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please sign in again."));
        if(rawTransactionId==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"UPI transaction ID is required.");
        String transactionId=rawTransactionId.trim();
        if(!TRANSACTION_ID.matcher(transactionId).matches()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a valid UPI transaction ID (5–100 characters).");
        if(requests.existsByTransactionIdIgnoreCase(transactionId)) throw new ResponseStatusException(HttpStatus.CONFLICT,"This transaction ID has already been submitted.");
        if(requests.existsByUserIdAndStatus(userId,"PENDING")) throw new ResponseStatusException(HttpStatus.CONFLICT,"You already have a pending membership payment request.");
        MembershipPaymentRequest request=new MembershipPaymentRequest();
        request.setUserId(userId); request.setUsername(user.getUsername()); request.setTransactionId(transactionId);
        request.setAmount(YEARLY_PRICE); request.setPlan("YEARLY"); request.setStatus("PENDING");
        return requests.save(request);
    }

    public List<MembershipPaymentRequest> allRequests(){return requests.findAllByOrderBySubmittedAtDesc();}

    @Transactional(readOnly=true)
    public MembershipSubscription current(Long userId) {
        return subscriptions.findByUserId(userId).filter(s->s.getExpiresAt()!=null && s.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElse(null);
    }

    @Transactional
    public MembershipPaymentRequest review(Long requestId, Long adminId, boolean approve) {
        MembershipPaymentRequest request=requests.findByIdForUpdate(requestId)
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Membership payment request not found."));
        if(!"PENDING".equals(request.getStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT,"This request has already been reviewed.");
        request.setReviewedAt(LocalDateTime.now()); request.setReviewedByUserId(adminId);
        if(!approve){request.setStatus("REJECTED");return requests.save(request);}

        users.findById(request.getUserId()).orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"The member account no longer exists."));
        LocalDateTime now=LocalDateTime.now();
        MembershipSubscription subscription=subscriptions.findByUserIdForUpdate(request.getUserId()).orElseGet(()->{
            MembershipSubscription created=new MembershipSubscription(); created.setUserId(request.getUserId()); return created;
        });
        LocalDateTime previousExpiry=subscription.getExpiresAt();
        LocalDateTime start=(previousExpiry!=null && previousExpiry.isAfter(now))?previousExpiry:now;
        if(subscription.getStartsAt()==null || previousExpiry==null || !previousExpiry.isAfter(now)) subscription.setStartsAt(now);
        subscription.setExpiresAt(start.plusYears(1));
        subscription.setStatus("ACTIVE"); subscription.setPlan("YEARLY");
        subscriptions.save(subscription);
        request.setStatus("APPROVED");
        return requests.save(request);
    }
}