package com.student.billhistory.security;

import com.student.billhistory.entity.AppUser;
import com.student.billhistory.entity.RefreshToken;
import com.student.billhistory.repository.AppUserRepository;
import com.student.billhistory.repository.JwtBlacklistRepository;
import com.student.billhistory.repository.RefreshTokenRepository;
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
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

/**
 * JWT token provider for generating, parsing, and validating access and refresh tokens.
 * 
 * <p>Uses HS256 signing with a configurable secret key. Access tokens contain:
 * <ul>
 *   <li>subject (sub): user email</li>
 *   <li>role: ADMIN or USER</li>
 *   <li>studentId: linked student ID (for USER role)</li>
 *   <li>jti: unique token ID for blacklisting</li>
 *   <li>type: "access"</li>
 *   <li>iat: issued at</li>
 *   <li>exp: expiration</li>
 * </ul>
 * 
 * <p>Refresh tokens are stored in the database with hashed values for security.
 * They support rotation (one-time use) and revocation.</p>
 * 
 * <p>Blacklist checking is delegated to {@link JwtBlacklistRepository}.
 * Refresh token management is delegated to {@link RefreshTokenRepository}.</p>
 */
@Component
@Slf4j
public class JwtTokenProvider {

    private final JwtBlacklistRepository blacklistRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AppUserRepository appUserRepository;
    private final String issuer;
    private final long accessTokenValidityMinutes;
    private final long refreshTokenValidityDays;
    private SecretKey secretKey;

    public JwtTokenProvider(JwtBlacklistRepository blacklistRepository,
                            RefreshTokenRepository refreshTokenRepository,
                            AppUserRepository appUserRepository,
                            @Value("${app.jwt.issuer:bill-history}") String issuer,
                            @Value("${app.jwt.secret:}") String secret,
                            @Value("${app.jwt.access-token-validity-minutes:60}") long accessTokenValidityMinutes,
                            @Value("${app.jwt.refresh-token-validity-days:7}") long refreshTokenValidityDays) {
        this.blacklistRepository = blacklistRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.appUserRepository = appUserRepository;
        this.issuer = issuer;
        this.accessTokenValidityMinutes = accessTokenValidityMinutes;
        this.refreshTokenValidityDays = refreshTokenValidityDays;
        
        if (secret == null || secret.isBlank()) {
            log.warn("JWT secret not configured, generating a random one (not suitable for production)");
            this.secretKey = Keys.secretKeyFor(io.jsonwebtoken.SignatureAlgorithm.HS256);
        } else {
            this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        }
    }

    @PostConstruct
    public void init() {
        log.info("JWT Token Provider initialized. Issuer: {}, Access Token Validity: {} minutes, Refresh Token Validity: {} days", 
                issuer, accessTokenValidityMinutes, refreshTokenValidityDays);
    }

    // ==================== Access Token Methods ====================

    /**
     * Generate a new access token for the given user.
     */
    public String generateAccessToken(AppUser user, String studentId) {
        Instant now = Instant.now();
        String jti = UUID.randomUUID().toString();

        return Jwts.builder()
                .issuer(issuer)
                .subject(user.getEmail())
                .claim("role", user.getRole().name())
                .claim("studentId", studentId)
                .claim("epoch", user.getTokenEpoch())
                .claim("type", "access")
                .id(jti)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenValidityMinutes, ChronoUnit.MINUTES)))
                .signWith(secretKey, io.jsonwebtoken.SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * Parse and validate an access token, returning its claims.
     * Does NOT check blacklist - use {@link #validateAccessToken(String)} for that.
     */
    public Claims parseAccessTokenClaims(String token) {
        Jws<Claims> jws = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token);
        Claims claims = jws.getPayload();
        
        // Verify it's an access token
        if (!"access".equals(claims.get("type", String.class))) {
            throw new JwtException("Invalid token type");
        }
        return claims;
    }

    /**
     * Validate access token signature, expiration, type, and check blacklist.
     * Returns claims if valid, throws exception if invalid.
     */
    public Claims validateAccessToken(String token) {
        Claims claims = parseAccessTokenClaims(token);

        // Check expiration
        if (claims.getExpiration().before(Date.from(Instant.now()))) {
            throw new JwtException("Access token expired");
        }

        // Check per-token blacklist (admin "ban this token", logout)
        String jti = claims.getId();
        if (jti != null && blacklistRepository.existsByJti(jti)) {
            throw new JwtException("Access token has been revoked");
        }

        // Check the user's session epoch (admin "revoke all sessions")
        Integer tokenEpoch = claims.get("epoch", Integer.class);
        AppUser user = appUserRepository.findById(claims.getSubject()).orElse(null);
        if (user == null) {
            throw new JwtException("User no longer exists");
        }
        if (tokenEpoch == null || !tokenEpoch.equals(user.getTokenEpoch())) {
            throw new JwtException("All sessions for this user have been revoked");
        }

        return claims;
    }

    /**
     * Alias used by {@link JwtAuthenticationFilter}: validates signature,
     * expiry, token type and the revocation blacklist in one call.
     */
    public Claims validateTokenAndCheckBlacklist(String token) {
        return validateAccessToken(token);
    }

    // ==================== Refresh Token Methods ====================

    /**
     * Generate a new refresh token for the given user and store it in the database.
     * Returns the plaintext refresh token (only time it's available in plaintext).
     */
    public String generateRefreshToken(AppUser user, String userAgent, String ipAddress) {
        String tokenId = UUID.randomUUID().toString();
        String rawToken = UUID.randomUUID().toString() + "." + UUID.randomUUID().toString();
        String tokenHash = hashToken(rawToken);

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setTokenId(tokenId);
        refreshToken.setSubject(user.getEmail());
        refreshToken.setTokenHash(tokenHash);
        refreshToken.setExpiresAt(LocalDateTime.now().plusDays(refreshTokenValidityDays));
        refreshToken.setUserAgent(userAgent);
        refreshToken.setIpAddress(ipAddress);
        
        refreshTokenRepository.save(refreshToken);
        
        log.info("Generated refresh token for user: {} (tokenId: {})", user.getEmail(), tokenId);
        return rawToken;
    }

    /** Result of a refresh-token rotation: the stored entity plus the NEW plaintext token. */
    public record RotatedRefreshToken(RefreshToken entity, String rawToken) {
    }

    /**
     * Validate a refresh token and rotate it: the old token is revoked and a new
     * one is stored. The plaintext new token is returned so the API can hand it
     * to the client (only time it is available).
     */
    public RotatedRefreshToken validateAndRotateRefreshToken(String rawToken, String userAgent, String ipAddress) {
        String tokenHash = hashToken(rawToken);
        
        // Find by hash (we need to check all non-revoked tokens for this hash)
        // For simplicity, we'll iterate - in production, consider indexing the hash
        var allTokens = refreshTokenRepository.findAll();
        RefreshToken storedToken = allTokens.stream()
                .filter(t -> t.getTokenHash().equals(tokenHash))
                .filter(t -> !t.isRevoked())
                .filter(t -> t.getExpiresAt().isAfter(LocalDateTime.now()))
                .findFirst()
                .orElse(null);

        if (storedToken == null) {
            throw new JwtException("Invalid or expired refresh token");
        }

        // Optional: verify device info matches (for additional security)
        if (userAgent != null && !userAgent.equals(storedToken.getUserAgent())) {
            log.warn("Refresh token used from different user agent: {} vs {}", userAgent, storedToken.getUserAgent());
            // Could throw exception or just log warning
        }

        // Rotation: create new refresh token, revoke old one
        String newTokenId = UUID.randomUUID().toString();
        String newRawToken = UUID.randomUUID().toString() + "." + UUID.randomUUID().toString();
        String newTokenHash = hashToken(newRawToken);

        RefreshToken newToken = new RefreshToken();
        newToken.setTokenId(newTokenId);
        newToken.setSubject(storedToken.getSubject());
        newToken.setTokenHash(newTokenHash);
        newToken.setExpiresAt(LocalDateTime.now().plusDays(refreshTokenValidityDays));
        newToken.setUserAgent(userAgent);
        newToken.setIpAddress(ipAddress);
        refreshTokenRepository.save(newToken);

        // Revoke old token
        storedToken.setRevoked(true);
        storedToken.setReplacedByTokenId(newTokenId);
        storedToken.setLastUsedAt(LocalDateTime.now());
        refreshTokenRepository.save(storedToken);

        log.info("Rotated refresh token for user: {} (old: {}, new: {})", 
                storedToken.getSubject(), storedToken.getTokenId(), newTokenId);

        // Return the NEW raw token to the client (only available at rotation time)
        return new RotatedRefreshToken(newToken, newRawToken);
    }

    /**
     * Validate refresh token without rotation (for inspection).
     */
    public RefreshToken validateRefreshToken(String rawToken) {
        String tokenHash = hashToken(rawToken);
        var allTokens = refreshTokenRepository.findAll();
        return allTokens.stream()
                .filter(t -> t.getTokenHash().equals(tokenHash))
                .filter(t -> !t.isRevoked())
                .filter(t -> t.getExpiresAt().isAfter(LocalDateTime.now()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Revoke a specific refresh token by its raw value.
     */
    public void revokeRefreshToken(String rawToken) {
        String tokenHash = hashToken(rawToken);
        var allTokens = refreshTokenRepository.findAll();
        allTokens.stream()
                .filter(t -> t.getTokenHash().equals(tokenHash))
                .filter(t -> !t.isRevoked())
                .findFirst()
                .ifPresent(t -> {
                    t.setRevoked(true);
                    refreshTokenRepository.save(t);
                    log.info("Revoked refresh token for user: {}", t.getSubject());
                });
    }

    /**
     * Revoke all refresh tokens for a user.
     */
    public void revokeAllRefreshTokens(String subject) {
        refreshTokenRepository.revokeAllBySubject(subject);
        log.info("Revoked all refresh tokens for user: {}", subject);
    }

    // ==================== Shared Methods ====================

    /**
     * Blacklist an access token by its JTI.
     *
     * @return true when the token was parsed and added to the blacklist
     */
    public boolean blacklistAccessToken(String token, String reason) {
        try {
            Claims claims = parseAccessTokenClaims(token);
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
                log.info("Blacklisted access token JTI: {} for user: {} (reason: {})", jti, subject, reason);
                return true;
            }
        } catch (JwtException e) {
            log.warn("Failed to blacklist access token: {}", e.getMessage());
        }
        return false;
    }

    /**
     * Bump the user's session epoch so every access token issued with the old
     * epoch fails validation immediately, and revoke all refresh tokens.
     * Used by the admin console's "Revoke sessions" action.
     */
    public void revokeAllUserSessions(String subject) {
        int updated = appUserRepository.incrementTokenEpoch(subject.toLowerCase());
        revokeAllRefreshTokens(subject);
        log.info("Revoked ALL sessions for user {} (rows updated: {})", subject, updated);
    }

    // ==================== Utility Methods ====================

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public Instant getAccessTokenExpiration(String token) {
        Claims claims = parseAccessTokenClaims(token);
        return claims.getExpiration().toInstant();
    }

    public String getAccessTokenSubject(String token) {
        Claims claims = parseAccessTokenClaims(token);
        return claims.getSubject();
    }

    public String getAccessTokenJti(String token) {
        Claims claims = parseAccessTokenClaims(token);
        return claims.getId();
    }

    public String getAccessTokenRole(String token) {
        Claims claims = parseAccessTokenClaims(token);
        return claims.get("role", String.class);
    }

    public String getAccessTokenStudentId(String token) {
        Claims claims = parseAccessTokenClaims(token);
        return claims.get("studentId", String.class);
    }

    @Getter
    public static class AccessTokenInfo {
        private final String jti;
        private final String subject;
        private final String role;
        private final String studentId;
        private final Instant issuedAt;
        private final Instant expiresAt;

        public AccessTokenInfo(Claims claims) {
            this.jti = claims.getId();
            this.subject = claims.getSubject();
            this.role = claims.get("role", String.class);
            this.studentId = claims.get("studentId", String.class);
            this.issuedAt = claims.getIssuedAt().toInstant();
            this.expiresAt = claims.getExpiration().toInstant();
        }
    }

    public AccessTokenInfo getAccessTokenInfo(String token) {
        Claims claims = parseAccessTokenClaims(token);
        return new AccessTokenInfo(claims);
    }
}