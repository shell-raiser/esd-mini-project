package com.student.billhistory.security;

import com.student.billhistory.entity.AppUser;
import com.student.billhistory.repository.JwtBlacklistRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

/**
 * JWT token provider for generating, parsing, and validating access tokens.
 * 
 * <p>Uses HS256 signing with a configurable secret key. Tokens contain:
 * <ul>
 *   <li>subject (sub): user email</li>
 *   <li>role: ADMIN or USER</li>
 *   <li>studentId: linked student ID (for USER role)</li>
 *   <li>jti: unique token ID for blacklisting</li>
 *   <li>iat: issued at</li>
 *   <li>exp: expiration</li>
 * </ul>
 * 
 * <p>Blacklist checking is delegated to {@link JwtBlacklistRepository}.</p>
 */
@Component
@Slf4j
public class JwtTokenProvider {

    private final JwtBlacklistRepository blacklistRepository;
    private final String issuer;
    private final long accessTokenValidityMinutes;
    private SecretKey secretKey;

    public JwtTokenProvider(JwtBlacklistRepository blacklistRepository,
                            @Value("${app.jwt.issuer:bill-history}") String issuer,
                            @Value("${app.jwt.secret:}") String secret,
                            @Value("${app.jwt.access-token-validity-minutes:60}") long accessTokenValidityMinutes) {
        this.blacklistRepository = blacklistRepository;
        this.issuer = issuer;
        this.accessTokenValidityMinutes = accessTokenValidityMinutes;
        
        if (secret == null || secret.isBlank()) {
            log.warn("JWT secret not configured, generating a random one (not suitable for production)");
            this.secretKey = Keys.secretKeyFor(io.jsonwebtoken.SignatureAlgorithm.HS256);
        } else {
            this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        }
    }

    @PostConstruct
    public void init() {
        log.info("JWT Token Provider initialized. Issuer: {}, Validity: {} minutes", issuer, accessTokenValidityMinutes);
    }

    /**
     * Generate a new access token for the given user.
     */
    public String generateToken(AppUser user, String studentId) {
        Instant now = Instant.now();
        String jti = UUID.randomUUID().toString();

        return Jwts.builder()
                .issuer(issuer)
                .subject(user.getEmail())
                .claim("role", user.getRole().name())
                .claim("studentId", studentId)
                .id(jti)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenValidityMinutes, ChronoUnit.MINUTES)))
                .signWith(secretKey, io.jsonwebtoken.SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * Parse and validate a token, returning its claims.
     * Does NOT check blacklist - use {@link #validateTokenAndCheckBlacklist(String)} for that.
     */
    public Claims parseClaims(String token) {
        Jws<Claims> jws = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token);
        return jws.getPayload();
    }

    /**
     * Validate token signature, expiration, and check blacklist.
     * Returns claims if valid, throws exception if invalid.
     */
    public Claims validateTokenAndCheckBlacklist(String token) {
        Claims claims = parseClaims(token);

        // Check expiration
        if (claims.getExpiration().before(Date.from(Instant.now()))) {
            throw new JwtException("Token expired");
        }

        // Check blacklist
        String jti = claims.getId();
        if (jti != null && blacklistRepository.existsByJti(jti)) {
            throw new JwtException("Token has been revoked");
        }

        return claims;
    }

    /**
     * Blacklist a token by its JTI.
     */
    public void blacklistToken(String token, String reason) {
        try {
            Claims claims = parseClaims(token);
            String jti = claims.getId();
            String subject = claims.getSubject();
            Date expiration = claims.getExpiration();

            if (jti != null && subject != null && expiration != null) {
                com.student.billhistory.entity.JwtBlacklist entry = new com.student.billhistory.entity.JwtBlacklist();
                entry.setJti(jti);
                entry.setSubject(subject);
                entry.setExpiresAt(expiration.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime());
                entry.setReason(reason);
                blacklistRepository.save(entry);
                log.info("Blacklisted token JTI: {} for user: {} (reason: {})", jti, subject, reason);
            }
        } catch (JwtException e) {
            log.warn("Failed to blacklist token: {}", e.getMessage());
        }
    }

    /**
     * Blacklist all tokens for a user (admin revoke all sessions).
     */
    public void blacklistAllUserTokens(String subject) {
        blacklistRepository.deleteBySubject(subject);
        log.info("Blacklisted all tokens for user: {}", subject);
    }

    /**
     * Get token expiration as Instant.
     */
    public Instant getExpiration(String token) {
        Claims claims = parseClaims(token);
        return claims.getExpiration().toInstant();
    }

    /**
     * Get token subject (email).
     */
    public String getSubject(String token) {
        Claims claims = parseClaims(token);
        return claims.getSubject();
    }

    /**
     * Get token JTI.
     */
    public String getJti(String token) {
        Claims claims = parseClaims(token);
        return claims.getId();
    }

    /**
     * Get token role claim.
     */
    public String getRole(String token) {
        Claims claims = parseClaims(token);
        return claims.get("role", String.class);
    }

    /**
     * Get token studentId claim.
     */
    public String getStudentId(String token) {
        Claims claims = parseClaims(token);
        return claims.get("studentId", String.class);
    }

    @Getter
    public static class TokenInfo {
        private final String jti;
        private final String subject;
        private final String role;
        private final String studentId;
        private final Instant issuedAt;
        private final Instant expiresAt;

        public TokenInfo(Claims claims) {
            this.jti = claims.getId();
            this.subject = claims.getSubject();
            this.role = claims.get("role", String.class);
            this.studentId = claims.get("studentId", String.class);
            this.issuedAt = claims.getIssuedAt().toInstant();
            this.expiresAt = claims.getExpiration().toInstant();
        }
    }

    /**
     * Get full token info without blacklist check.
     */
    public TokenInfo getTokenInfo(String token) {
        Claims claims = parseClaims(token);
        return new TokenInfo(claims);
    }
}