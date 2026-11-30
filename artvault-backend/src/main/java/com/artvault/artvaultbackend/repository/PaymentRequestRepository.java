package com.artvault.artvaultbackend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.artvault.artvaultbackend.entity.PaymentRequest;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, Long> {

    List<PaymentRequest> findAllByOrderBySubmittedAtDesc();

    List<PaymentRequest> findByStatusOrderBySubmittedAtDesc(String status);

    boolean existsByUpiTransactionIdIgnoreCase(String upiTransactionId);

    boolean existsByUsernameIgnoreCaseAndStatus(String username, String status);

    boolean existsByEmailIgnoreCaseAndStatus(String email, String status);
}