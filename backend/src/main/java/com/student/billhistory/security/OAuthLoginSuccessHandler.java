package com.student.billhistory.security;

import com.student.billhistory.entity.AppUser;
import com.student.billhistory.service.DataService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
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
 * Every failure path carries an explicit reason code so the SPA can display
 * a useful message instead of a silent "login failed".
 */
@Component
@Slf4j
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
            log.error("OAuth success handler received a non-OAuth2 authentication: {}",
                    authentication == null ? null : authentication.getClass().getName());
            redirectWithError(request, response, "login_failed", "unexpected_authentication_type");
            return;
        }

        // Prefer the explicit email attribute: OIDC principals otherwise name themselves
        // with Google's numeric "sub" ID (e.g. 117874948470908939473).
        Object emailAttr = oauth.getPrincipal().getAttribute("email");
        String email = emailAttr != null ? emailAttr.toString() : oauth.getName();
        log.info("Google OAuth login succeeded for principal: {} (token name: {})", email, oauth.getName());

        AppUser user = appUserService.getUser(email);
        if (user == null) {
            // Google auth worked, but no app_users row was found/created for this email.
            log.error("No app_users row for principal '{}' (authorities: {}). Check "
                            + "app.security.*-emails and the app_users table.",
                    email, oauth.getAuthorities());
            redirectWithError(request, response, "login_failed", "user_not_found_after_oauth");
            return;
        }

        try {
            String studentId = null;
            var student = dataService.getStudentByEmail(email);
            if (student != null) {
                studentId = student.getStudentId();
            }

            String accessToken = jwtTokenProvider.generateAccessToken(user, studentId);
            String refreshToken = jwtTokenProvider.generateRefreshToken(
                    user, request.getHeader("User-Agent"), request.getRemoteAddr());

            String targetUrl = frontendUrl + "/#access_token=" + enc(accessToken)
                    + "&refresh_token=" + enc(refreshToken)
                    + "&role=" + enc(user.getRole().name())
                    + (studentId != null ? "&studentId=" + enc(studentId) : "")
                    + "&login=success";
            log.info("Redirecting OAuth user {} to SPA (role={}, studentId={})",
                    email, user.getRole(), studentId);
            getRedirectStrategy().sendRedirect(request, response, targetUrl);
        } catch (Exception ex) {
            log.error("Failed to issue tokens for {} after OAuth login", email, ex);
            redirectWithError(request, response, "login_failed",
                    "token_issue_failed: " + ex.getClass().getSimpleName());
        }
    }

    /** Failures always use a query parameter (?error=...&reason=...) - the SPA reads both forms. */
    private void redirectWithError(HttpServletRequest request, HttpServletResponse response,
                                   String code, String reason) throws IOException {
        String url = frontendUrl + "/?error=" + enc(code) + "&reason=" + enc(reason);
        getRedirectStrategy().sendRedirect(request, response, url);
    }

    private static String enc(String value) {
        return URLEncoder.encode(value == null ? "null" : value, StandardCharsets.UTF_8);
    }
}
