package com.student.billhistory.security;

import com.student.billhistory.entity.AppUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Filter that extracts JWT from Authorization header, validates it,
 * checks blacklist, and sets up Spring Security authentication.
 * 
 * <p>Runs once per request (OncePerRequestFilter). Expects header:
 * {@code Authorization: Bearer &lt;token&gt;}</p>
 * 
 * <p>Public endpoints (/api/auth/me, /api/auth/logout, /oauth2/**, /error) 
 * are skipped by SecurityConfig's permitAll rules, so this filter won't 
 * reject requests to those paths - they just won't have authentication set.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final AppUserService appUserService;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {

        String token = extractToken(request);
        
        if (token != null) {
            try {
                // Validate token and check blacklist
                var claims = jwtTokenProvider.validateTokenAndCheckBlacklist(token);
                
                String email = claims.getSubject();
                String role = claims.get("role", String.class);
                String studentId = claims.get("studentId", String.class);

                // Load user to ensure they still exist and get fresh role
                AppUser user = appUserService.getUser(email);
                if (user != null) {
                    List<GrantedAuthority> authorities = List.of(
                            new SimpleGrantedAuthority("ROLE_" + user.getRole().name())
                    );

                    var authentication = new UsernamePasswordAuthenticationToken(
                            user, null, authorities
                    );
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    
                    log.debug("Authenticated user: {} with role: {}", email, user.getRole());
                } else {
                    log.debug("User not found in DB: {}", email);
                }

            } catch (Exception e) {
                log.debug("JWT validation failed: {}", e.getMessage());
                // Don't set authentication - let SecurityConfig's entry point handle 401
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader(AUTH_HEADER);
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length());
        }
        return null;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = request.getServletPath();
        // Skip filter for OAuth2 endpoints, error page, and auth endpoints that handle their own logic
        return path.startsWith("/oauth2/") 
            || path.startsWith("/login/") 
            || "/error".equals(path)
            || "/api/auth/me".equals(path)  // allow unauthenticated check
            || "/api/auth/logout".equals(path); // logout will be handled by controller
    }
}