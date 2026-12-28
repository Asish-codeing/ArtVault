package com.artvault.artvaultbackend.repository;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import com.artvault.artvaultbackend.entity.MembershipPaymentRequest;

public interface MembershipPaymentRequestRepository extends JpaRepository<MembershipPaymentRequest, Long> {
    boolean existsByTransactionIdIgnoreCase(String transactionId);
    boolean existsByUserIdAndStatus(Long userId, String status);
    List<MembershipPaymentRequest> findAllByOrderBySubmittedAtDesc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from MembershipPaymentRequest r where r.id = :id")
    Optional<MembershipPaymentRequest> findByIdForUpdate(@Param("id") Long id);
}