package com.example.bai2.service;

import com.example.bai2.dto.AuthResponse;
import com.example.bai2.dto.LoginRequest;
import com.example.bai2.dto.RefreshRequest;
import com.example.bai2.model.Account;
import com.example.bai2.model.TokenSession;
import com.example.bai2.repository.AccountRepository;
import com.example.bai2.repository.TokenSessionRepository;
import io.jsonwebtoken.JwtException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final AccountRepository accountRepository;
    private final TokenSessionRepository tokenSessionRepository;
    private final JwtService jwtService;

    public AuthService(
            AuthenticationManager authenticationManager,
            AccountRepository accountRepository,
            TokenSessionRepository tokenSessionRepository,
            JwtService jwtService
    ) {
        this.authenticationManager = authenticationManager;
        this.accountRepository = accountRepository;
        this.tokenSessionRepository = tokenSessionRepository;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        log.info("Login attempt for user: {}", request.username());
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password())
            );

            Account account = accountRepository.findByUsername(request.username())
                    .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));
            
            String refreshToken = jwtService.generateRefreshToken(account);
            TokenSession tokenSession = tokenSessionRepository.save(TokenSession.builder()
                    .refreshTokenValue(refreshToken)
                    .revoked(false)
                    .expired(false)
                    .account(account)
                    .build());
            String accessToken = jwtService.generateAccessToken(account, tokenSession.getId());

            log.info("User {} logged in successfully", account.getUsername());
            return new AuthResponse(accessToken, refreshToken);
        } catch (Exception e) {
            log.warn("Failed login attempt for user: {}", request.username());
            throw e;
        }
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        log.debug("Attempting to refresh token");
        try {
            TokenSession tokenSession = tokenSessionRepository.findByRefreshTokenValue(request.refreshToken())
                    .filter(session -> !session.isRevoked())
                    .filter(session -> !session.isExpired())
                    .orElseThrow(() -> new IllegalArgumentException("Refresh token is invalid or revoked"));

            Account account = tokenSession.getAccount();
            if (jwtService.isTokenValid(request.refreshToken(), account)) {
                String accessToken = jwtService.generateAccessToken(account, tokenSession.getId());
                log.info("Token refreshed successfully for user: {}", account.getUsername());
                return new AuthResponse(accessToken, request.refreshToken());
            }
            
            tokenSession.setExpired(true);
            tokenSessionRepository.save(tokenSession);
            log.warn("Refresh token validation failed for user: {}", account.getUsername());
            throw new IllegalArgumentException("Refresh token has expired");
        } catch (JwtException | IllegalArgumentException exception) {
            log.warn("Token refresh failed: {}", exception.getMessage());
            throw new IllegalArgumentException("Refresh token has expired");
        }
    }

    @Transactional
    public void logout(Account account) {
        log.info("Logout attempt for user: {}", account.getUsername());
        List<TokenSession> revokedSessions = tokenSessionRepository.findAllValidSessionsByAccountId(account.getId())
                .stream()
                .peek(session -> {
                    session.setRevoked(true);
                    session.setExpired(true);
                })
                .toList();

        tokenSessionRepository.saveAll(revokedSessions);
        log.info("User {} logged out. {} session(s) revoked.", account.getUsername(), revokedSessions.size());
        SecurityContextHolder.clearContext();
    }
}
