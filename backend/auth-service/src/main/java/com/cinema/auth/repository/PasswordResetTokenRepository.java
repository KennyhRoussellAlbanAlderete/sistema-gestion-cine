package com.cinema.auth.repository;

import com.cinema.auth.model.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Integer> {

    /** Último código vigente (no usado) del usuario. */
    Optional<PasswordResetToken> findFirstByUsernameAndUsedFalseOrderByCreatedAtDesc(String username);

    boolean existsByToken(String token);
}
