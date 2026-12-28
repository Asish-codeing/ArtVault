package com.artvault.artvaultbackend.repository;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import com.artvault.artvaultbackend.entity.MembershipSubscription;

public interface MembershipSubscriptionRepository extends JpaRepository<MembershipSubscription, Long> {
    Optional<MembershipSubscription> findByUserId(Long userId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from MembershipSubscription s where s.userId = :userId")
    Optional<MembershipSubscription> findByUserIdForUpdate(@Param("userId") Long userId);
}