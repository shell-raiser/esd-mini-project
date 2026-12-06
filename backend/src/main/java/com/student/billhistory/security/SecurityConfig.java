package com.student.billhistory.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Security configuration: Google OAuth2 login (session cookie based) with
 * role-based access control.
 *
 * <p>Rules:</p>
 * <ul>
 *   <li>{@code /api/auth/me}, {@code /api/auth/logout}, {@code /error} - public
 *       (so the SPA can probe its session without being redirected)</li>
 *   <li>{@code /api/admin/**} - ROLE_ADMIN only</li>
 *   <li>everything else ({@code /api/bills/**}) - any authenticated user</li>
 *   <li>{@code /oauth2/authorization/google} and {@code /login/oauth2/code/*} -
 *       Spring Security's OAuth2 login endpoints (public by definition)</li>
 * </ul>
 *
 * <p>API calls made via XHR get JSON 401/403 responses (never a redirect to
 * Google), while full-page navigations go through the normal OAuth2 flow.</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final OAuthLoginSuccessHandler successHandler;
    private final OAuthLoginFailureHandler failureHandler;
    private final CustomOAuth2UserService customOAuth2UserService;
    private final String frontendUrl;

    public SecurityConfig(OAuthLoginSuccessHandler successHandler,
                          OAuthLoginFailureHandler failureHandler,
                          CustomOAuth2UserService customOAuth2UserService,
                          @Value("${app.oauth.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.successHandler = successHandler;
        this.failureHandler = failureHandler;
        this.customOAuth2UserService = customOAuth2UserService;
        this.frontendUrl = frontendUrl;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable()) // cookie + same-origin SPA demo; see README security notes
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/", "/error", "/api/auth/me", "/api/auth/logout").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .oauth2Login(oauth -> oauth
                        .authorizationEndpoint(endpoint -> endpoint.baseUri("/oauth2/authorization"))
                        .userInfoEndpoint(userInfo -> userInfo.userService(customOAuth2UserService))
                        .successHandler(successHandler)
                        .failureHandler(failureHandler))
                .logout(logout -> logout.disable()) // handled by POST /api/auth/logout
                .exceptionHandling(ex -> ex
                        // XHR without a session -> 401 JSON instead of a redirect to Google
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(401);
                            response.setContentType("application/json");
                            response.getWriter().write(
                                    "{\"authenticated\":false,\"message\":\"Authentication required\"}");
                        })
                        // Authenticated but insufficient role -> 403 JSON
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(403);
                            response.setContentType("application/json");
                            response.getWriter().write(
                                    "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"Access denied\"}");
                        }));
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(frontendUrl));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
