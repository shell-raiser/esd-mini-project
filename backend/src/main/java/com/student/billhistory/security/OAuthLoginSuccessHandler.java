package com.student.billhistory.security;

import com.student.billhistory.entity.AppUser;
import com.student.billhistory.service.DataService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * After a successful Google login, generates an access token + refresh token 
 * and redirects to the React app with both tokens in the URL fragment.
 * The SPA extracts the tokens from window.location.hash and stores them.
 */
@Component
public class OAuthLoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final JwtTokenProvider jwtTokenProvider;
    private final DataService dataService;
    private final AppUserService appUserService;
    private final String frontendUrl;

    public OAuthLoginSuccessHandler(JwtTokenProvider jwtTokenProvider,
                                    DataService dataService,
                                    AppUserService appUserService,
                                    @Value("${app.oauth.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.dataService = dataService;
        this.appUserService = appUserService;
        this.frontendUrl = frontendUrl;
        setDefaultTargetUrl(frontendUrl + "/#login=success");
        setAlwaysUseDefaultTargetUrl(true);
    }

    @Override
    protected void handle(HttpServletRequest request, HttpServletResponse response,
                          Authentication authentication) throws IOException {
        
        if (!(authentication instanceof OAuth2AuthenticationToken oauth)) {
            // Fallback to default behavior
            try {
                super.handle(request, response, authentication);
            } catch (jakarta.servlet.ServletException e) {
                throw new IOException(e);
            }
            return;
        }

        String email = oauth.getName(); // email is the "name" attribute (see CustomOAuth2UserService)
        AppUser user = appUserService.getUser(email);
        if (user == null) {
            // Should not happen if CustomOAuth2UserService worked correctly
            getRedirectStrategy().sendRedirect(request, response, 
                frontendUrl + "/#error=login_failed");
            return;
        }

        // Get linked student ID
        String studentId = null;
        var student = dataService.getStudentByEmail(email);
        if (student != null) {
            studentId = student.getStudentId();
        }

        // Get client info for refresh token
        String userAgent = request.getHeader("User-Agent");
        String ipAddress = request.getRemoteAddr();

        // Generate access token
        String accessToken = jwtTokenProvider.generateAccessToken(user, studentId);

        // Generate refresh token (stored in DB, returns plaintext for client)
        String refreshToken = jwtTokenProvider.generateRefreshToken(user, userAgent, ipAddress);

        // Redirect to frontend with both tokens in fragment
        String targetUrl = frontendUrl + "/#access_token=" + URLEncoder.encode(accessToken, StandardCharsets.UTF_8)
                + "&refresh_token=" + URLEncoder.encode(refreshToken, StandardCharsets.UTF_8)
                + "&role=" + URLEncoder.encode(user.getRole().name(), StandardCharsets.UTF_8)
                + (studentId != null ? "&studentId=" + URLEncoder.encode(studentId, StandardCharsets.UTF_8) : "")
                + "&login=success";

        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }
}