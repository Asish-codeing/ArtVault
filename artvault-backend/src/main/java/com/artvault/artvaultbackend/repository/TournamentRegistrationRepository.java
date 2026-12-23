package com.artvault.artvaultbackend.repository;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.artvault.artvaultbackend.entity.TournamentRegistration;
public interface TournamentRegistrationRepository extends JpaRepository<TournamentRegistration,Long>{
 List<TournamentRegistration> findAllByOrderBySubmittedAtDesc();
}