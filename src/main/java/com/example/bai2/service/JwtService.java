package com.example.bai2.service;

import com.example.bai2.config.JwtProperties;
import com.example.bai2.model.Account;
import com.example.bai2.model.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.crypto.SecretKey;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final JwtProperties jwtProperties;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    public String generateAccessToken(Account account, Long sessionId) {
        List<String> roles = account.getRoles().stream()
                .map(Role::getRoleName)
                .toList();

        return buildToken(
                Map.of("roles", roles, "sessionId", sessionId, "tokenType", "ACCESS"),
                account,
                jwtProperties.accessTokenExpiration()
        );
    }

    public String generateRefreshToken(Account account) {
        return buildToken(Map.of("tokenType", "REFRESH"), account, jwtProperties.refreshTokenExpiration());
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Long extractSessionId(String token) {
        Number sessionId = extractClaim(token, claims -> claims.get("sessionId", Number.class));
        return sessionId == null ? null : sessionId.longValue();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        String username = extractUsername(token);
        return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
    }

    private String buildToken(Map<String, Object> claims, Account account, long expiration) {
        Date now = new Date();
        Date expiresAt = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .claims(claims)
                .subject(account.getUsername())
                .issuedAt(now)
                .expiration(expiresAt)
                .signWith(getSignInKey())
                .compact();
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    private <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        Claims claims = Jwts.parser()
                .verifyWith(getSignInKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return claimsResolver.apply(claims);
    }

    private SecretKey getSignInKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.secretKey()));
    }
}
