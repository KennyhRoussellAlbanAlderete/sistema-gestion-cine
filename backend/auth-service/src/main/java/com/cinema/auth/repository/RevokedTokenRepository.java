package com.cinema.auth.repository;

import com.cinema.auth.model.RevokedToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RevokedTokenRepository extends JpaRepository<RevokedToken, Integer> {
    boolean existsByToken(String token);
}
