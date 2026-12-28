package com.artvault.artvaultbackend.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import com.artvault.artvaultbackend.entity.MembershipSubscription;

public interface MembershipSubscriptionRepository extends JpaRepository<MembershipSubscription, Long> {
    Optional<MembershipSubscription> findByUserId(Long userId);

}