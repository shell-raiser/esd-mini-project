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
 * After a successful Google login, generates a JWT and redirects to the React app
 * with the token in the URL fragment (not query param, so it's not sent to server logs).
 * The SPA extracts the token from window.location.hash and stores it.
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

        // Generate JWT
        String token = jwtTokenProvider.generateToken(user, studentId);

        // Redirect to frontend with token in fragment
        String targetUrl = frontendUrl + "/#token=" + URLEncoder.encode(token, StandardCharsets.UTF_8)
                + "&role=" + URLEncoder.encode(user.getRole().name(), StandardCharsets.UTF_8)
                + (studentId != null ? "&studentId=" + URLEncoder.encode(studentId, StandardCharsets.UTF_8) : "")
                + "&login=success";

        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }
}