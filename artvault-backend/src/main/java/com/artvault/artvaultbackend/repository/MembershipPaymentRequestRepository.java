package com.artvault.artvaultbackend.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import com.artvault.artvaultbackend.entity.MembershipPaymentRequest;

public interface MembershipPaymentRequestRepository extends JpaRepository<MembershipPaymentRequest, Long> {
    boolean existsByTransactionIdIgnoreCase(String transactionId);
    boolean existsByUserIdAndStatus(Long userId, String status);
    List<MembershipPaymentRequest> findAllByOrderBySubmittedAtDesc();
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update MembershipPaymentRequest r set r.status = 'PROCESSING' where r.id = :id and r.status = 'PENDING'")
    int claimPending(@Param("id") Long id);
}