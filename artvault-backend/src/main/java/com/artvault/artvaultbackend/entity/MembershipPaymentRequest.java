package com.artvault.artvaultbackend.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "artvault_membership_payment_requests")
public class MembershipPaymentRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false) private Long userId;
    @Column(nullable = false, length = 30) private String username;
    @Column(nullable = false, unique = true, length = 100) private String transactionId;
    @Column(nullable = false, precision = 10, scale = 2) private BigDecimal amount = new BigDecimal("20.00");
    @Column(nullable = false, length = 20) private String plan = "YEARLY";
    @Column(nullable = false, length = 20) private String status = "PENDING";
    @Column(nullable = false, updatable = false) private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
    private Long reviewedByUserId;

    @PrePersist protected void onCreate() {
        if (submittedAt == null) submittedAt = LocalDateTime.now();
        if (amount == null) amount = new BigDecimal("20.00");
        if (plan == null) plan = "YEARLY";
        if (status == null) status = "PENDING";
    }
    public Long getId(){return id;}
    public Long getUserId(){return userId;}
    public void setUserId(Long v){userId=v;}
    public String getUsername(){return username;}
    public void setUsername(String v){username=v;}
    public String getTransactionId(){return transactionId;}
    public void setTransactionId(String v){transactionId=v;}
    public BigDecimal getAmount(){return amount;}
    public void setAmount(BigDecimal v){amount=v;}
    public String getPlan(){return plan;}
    public void setPlan(String v){plan=v;}
    public String getStatus(){return status;}
    public void setStatus(String v){status=v;}
    public LocalDateTime getSubmittedAt(){return submittedAt;}
    public LocalDateTime getReviewedAt(){return reviewedAt;}
    public void setReviewedAt(LocalDateTime v){reviewedAt=v;}
    public Long getReviewedByUserId(){return reviewedByUserId;}
    public void setReviewedByUserId(Long v){reviewedByUserId=v;}
}