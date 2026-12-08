package com.student.billhistory.controller;

import com.student.billhistory.dto.AuthLoginRequest;
import com.student.billhistory.dto.AuthLoginResponse;
import com.student.billhistory.dto.AuthMeResponse;
import com.student.billhistory.entity.AppUser;
import com.student.billhistory.security.AppUserService;
import com.student.billhistory.security.JwtTokenProvider;
import com.student.billhistory.service.DataService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * JWT-based authentication endpoints.
 * 
 * <ul>
 *   <li>{@code POST /api/auth/login} - Accept JWT from OAuth redirect, validate, return user info</li>
 *   <li>{@code GET  /api/auth/me}     - Current user info from JWT (validated by filter)</li>
 *   <li>{@code POST /api/auth/logout} - Blacklist current JWT</li>
 *   <li>{@code POST /api/auth/refresh} - (Optional) Refresh access token</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AppUserService appUserService;
    private final DataService dataService;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthController(AppUserService appUserService,
                          DataService dataService,
                          JwtTokenProvider jwtTokenProvider) {
        this.appUserService = appUserService;
        this.dataService = dataService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * Accept JWT from frontend (received via OAuth redirect fragment), validate it,
     * and return user info. This replaces the session-based /api/auth/me probe.
     */
    @PostMapping("/login")
    public ResponseEntity<AuthLoginResponse> login(@RequestBody AuthLoginRequest request) {
        String token = request.getToken();
        if (token == null || token.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(new AuthLoginResponse(false, "Token is required", null));
        }

        try {
            var claims = jwtTokenProvider.validateTokenAndCheckBlacklist(token);
            String email = claims.getSubject();
            String role = claims.get("role", String.class);
            String studentId = claims.get("studentId", String.class);

            AppUser user = appUserService.getUser(email);
            if (user == null) {
                return ResponseEntity.status(401)
                        .body(new AuthLoginResponse(false, "User not found", null));
            }

            // Verify role matches (defense in depth)
            if (!user.getRole().name().equals(role)) {
                return ResponseEntity.status(401)
                        .body(new AuthLoginResponse(false, "Role mismatch", null));
            }

            var student = dataService.getStudentByEmail(email);
            String linkedStudentId = student != null ? student.getStudentId() : null;

            return ResponseEntity.ok(new AuthLoginResponse(
                    true,
                    "Login successful",
                    new AuthLoginResponse.UserInfo(
                            user.getEmail(),
                            user.getFullName(),
                            user.getRole(),
                            user.getPictureUrl(),
                            linkedStudentId
                    )
            ));

        } catch (Exception e) {
            return ResponseEntity.status(401)
                    .body(new AuthLoginResponse(false, "Invalid or expired token: " + e.getMessage(), null));
        }
    }

    /**
     * Get current user info from the JWT (validated by JwtAuthenticationFilter).
     * The filter sets up SecurityContextHolder with the authenticated user.
     */
    @GetMapping("/me")
    public AuthMeResponse me() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() 
                || !(authentication.getPrincipal() instanceof AppUser user)) {
            return AuthMeResponse.anonymous();
        }

        var student = dataService.getStudentByEmail(user.getEmail());
        return new AuthMeResponse(
                true,
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getPictureUrl(),
                student == null ? null : student.getStudentId()
        );
    }

    /**
     * Logout: blacklist the current JWT so it can't be used again.
     * The token is extracted from the Authorization header by the filter.
     */
    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            try {
                jwtTokenProvider.blacklistToken(token, "logout");
            } catch (Exception e) {
                // Log but don't fail - token might already be invalid/expired
            }
        }
        SecurityContextHolder.clearContext();
        return Map.of("success", true, "message", "Logged out");
    }

    /**
     * Admin endpoint: revoke all tokens for a specific user.
     */
    @PostMapping("/admin/revoke/{email}")
    public Map<String, Object> revokeUserTokens(@org.springframework.web.bind.annotation.PathVariable String email) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            return Map.of("success", false, "message", "Admin access required");
        }
        
        jwtTokenProvider.blacklistAllUserTokens(email.toLowerCase());
        return Map.of("success", true, "message", "All tokens revoked for " + email);
    }
}