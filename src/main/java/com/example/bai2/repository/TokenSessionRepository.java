package com.example.bai2.repository;

import com.example.bai2.model.TokenSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TokenSessionRepository extends JpaRepository<TokenSession, Long> {

    Optional<TokenSession> findByRefreshTokenValue(String refreshTokenValue);

    @Query("""
            select ts from TokenSession ts
            where ts.account.id = :accountId
            and ts.revoked = false
            and ts.expired = false
            """)
    List<TokenSession> findAllValidSessionsByAccountId(@Param("accountId") Long accountId);
}
