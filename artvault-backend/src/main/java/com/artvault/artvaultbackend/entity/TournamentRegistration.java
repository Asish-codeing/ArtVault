package com.artvault.artvaultbackend.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "artvault_tournament_registrations")
public class TournamentRegistration {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false,length=80) private String leaderGameName;
    @Column(nullable=false,length=254) private String leaderEmail;
    @Column(nullable=false,length=40) private String memberTwoId;
    @Column(nullable=false,length=40) private String memberThreeId;
    @Column(nullable=false,length=40) private String memberFourId;
    @Column(nullable=false,length=100,unique=true) private String upiTransactionId;
    @Column(nullable=false,precision=10,scale=2) private java.math.BigDecimal amount = new java.math.BigDecimal("120.00");
    @Column(nullable=false,length=20) private String status = "PENDING";
    @Column(nullable=false,updatable=false) private LocalDateTime submittedAt;
    @PrePersist void created(){ submittedAt=LocalDateTime.now(); }
    public Long getId(){return id;}
    public String getLeaderGameName(){return leaderGameName;} public void setLeaderGameName(String v){leaderGameName=v;}
    public String getLeaderEmail(){return leaderEmail;} public void setLeaderEmail(String v){leaderEmail=v;}
    public String getMemberTwoId(){return memberTwoId;} public void setMemberTwoId(String v){memberTwoId=v;}
    public String getMemberThreeId(){return memberThreeId;} public void setMemberThreeId(String v){memberThreeId=v;}
    public String getMemberFourId(){return memberFourId;} public void setMemberFourId(String v){memberFourId=v;}
    public String getUpiTransactionId(){return upiTransactionId;} public void setUpiTransactionId(String v){upiTransactionId=v;}
    public java.math.BigDecimal getAmount(){return amount;} public void setAmount(java.math.BigDecimal v){amount=v;}
    public String getStatus(){return status;} public void setStatus(String v){status=v;}
    public LocalDateTime getSubmittedAt(){return submittedAt;}
}