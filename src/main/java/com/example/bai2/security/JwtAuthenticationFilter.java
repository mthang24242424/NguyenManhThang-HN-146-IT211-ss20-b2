package com.example.bai2.security;

import com.example.bai2.repository.TokenSessionRepository;
import com.example.bai2.service.AccountDetailsService;
import com.example.bai2.service.JwtService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AccountDetailsService accountDetailsService;
    private final TokenSessionRepository tokenSessionRepository;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            AccountDetailsService accountDetailsService,
            TokenSessionRepository tokenSessionRepository
    ) {
        this.jwtService = jwtService;
        this.accountDetailsService = accountDetailsService;
        this.tokenSessionRepository = tokenSessionRepository;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            log.debug("No JWT token found in Authorization header for request: {}", request.getRequestURI());
            filterChain.doFilter(request, response);
            return;
        }

        String jwt = authorizationHeader.substring(BEARER_PREFIX.length());

        try {
            String username = jwtService.extractUsername(jwt);
            Long sessionId = jwtService.extractSessionId(jwt);

            if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = accountDetailsService.loadUserByUsername(username);
                boolean sessionExistsAndValid = sessionId != null && tokenSessionRepository.findById(sessionId)
                        .filter(session -> !session.isRevoked())
                        .filter(session -> !session.isExpired())
                        .filter(session -> session.getAccount().getUsername().equals(username))
                        .isPresent();

                if (jwtService.isTokenValid(jwt, userDetails) && sessionExistsAndValid) {
                    log.debug("JWT token validated successfully for user: {}", username);
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                } else {
                    log.warn("JWT token validation failed. Token valid: {}, Session valid: {}", 
                            jwtService.isTokenValid(jwt, userDetails), sessionExistsAndValid);
                    response.setStatus(HttpStatus.UNAUTHORIZED.value());
                    return;
                }
            }
        } catch (JwtException e) {
            log.warn("JWT parsing failed: {}", e.getMessage());
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            return;
        } catch (IllegalArgumentException e) {
            log.warn("Invalid JWT token: {}", e.getMessage());
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            return;
        }

        filterChain.doFilter(request, response);
    }
}
