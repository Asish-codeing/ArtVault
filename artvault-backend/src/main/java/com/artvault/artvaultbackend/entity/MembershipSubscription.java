package com.artvault.artvaultbackend.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "artvault_membership_subscriptions", uniqueConstraints = @UniqueConstraint(columnNames = "userId"))
public class MembershipSubscription {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true) private Long userId;
    @Column(nullable = false, length = 20) private String status = "INACTIVE";
    @Column(length = 20) private String plan = "YEARLY";
    private LocalDateTime startsAt;
    private LocalDateTime expiresAt;
    private LocalDateTime updatedAt;

    @PrePersist @PreUpdate protected void touch(){updatedAt=LocalDateTime.now();}
    public Long getId(){return id;}
    public Long getUserId(){return userId;}
    public void setUserId(Long v){userId=v;}
    public String getStatus(){return status;}
    public void setStatus(String v){status=v;}
    public String getPlan(){return plan;}
    public void setPlan(String v){plan=v;}
    public LocalDateTime getStartsAt(){return startsAt;}
    public void setStartsAt(LocalDateTime v){startsAt=v;}
    public LocalDateTime getExpiresAt(){return expiresAt;}
    public void setExpiresAt(LocalDateTime v){expiresAt=v;}
    public LocalDateTime getUpdatedAt(){return updatedAt;}
    public void setUpdatedAt(LocalDateTime v){updatedAt=v;}
}