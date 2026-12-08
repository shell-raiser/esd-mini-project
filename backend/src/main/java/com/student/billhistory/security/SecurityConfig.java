package com.student.billhistory.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Security configuration: JWT-based authentication with Google OAuth2 login
 * and role-based access control.
 * 
 * <p>Rules:</p>
 * <ul>
 *   <li>{@code /api/auth/login}, {@code /api/auth/me}, {@code /api/auth/logout}, {@code /error} - public</li>
 *   <li>{@code /api/admin/**} - ROLE_ADMIN only</li>
 *   <li>everything else ({@code /api/bills/**}) - any authenticated user</li>
 *   <li>{@code /oauth2/authorization/google} and {@code /login/oauth2/code/*} - Spring Security's OAuth2 login endpoints</li>
 * </ul>
 * 
 * <p>Authentication flow:</p>
 * <ol>
 *   <li>User clicks "Sign in with Google" -> redirects to /oauth2/authorization/google</li>
 *   <li>Google OAuth2 completes -> CustomOAuth2UserService loads user + RBAC</li>
 *   <li>OAuthLoginSuccessHandler generates JWT and redirects to frontend with token</li>
 *   <li>Frontend stores JWT and sends it in Authorization header for API calls</li>
 *   <li>JwtAuthenticationFilter validates JWT on each request</li>
 * </ol>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final OAuthLoginSuccessHandler successHandler;
    private final OAuthLoginFailureHandler failureHandler;
    private final CustomOAuth2UserService customOAuth2UserService;
    private final CustomOidcUserService customOidcUserService;
    private final String frontendUrl;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          OAuthLoginSuccessHandler successHandler,
                          OAuthLoginFailureHandler failureHandler,
                          CustomOAuth2UserService customOAuth2UserService,
                          CustomOidcUserService customOidcUserService,
                          @Value("${app.oauth.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.successHandler = successHandler;
        this.failureHandler = failureHandler;
        this.customOAuth2UserService = customOAuth2UserService;
        this.customOidcUserService = customOidcUserService;
        this.frontendUrl = frontendUrl;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable()) // JWT in header, no CSRF needed
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/", "/error", "/api/auth/login", "/api/auth/refresh", "/api/auth/me", "/api/auth/logout").permitAll()
                        .requestMatchers("/api/admin/**", "/api/auth/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2Login(oauth -> oauth
                        .authorizationEndpoint(endpoint -> endpoint.baseUri("/oauth2/authorization"))
                        .userInfoEndpoint(userInfo -> userInfo
                                .userService(customOAuth2UserService)
                                .oidcUserService(customOidcUserService))
                        .successHandler(successHandler)
                        .failureHandler(failureHandler))
                .exceptionHandling(ex -> ex
                        // Unauthenticated -> 401 JSON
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
                        }))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(frontendUrl));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true); // Not needed for JWT but kept for OAuth2 redirects
        config.setExposedHeaders(List.of("Authorization")); // Allow frontend to read Authorization header
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}