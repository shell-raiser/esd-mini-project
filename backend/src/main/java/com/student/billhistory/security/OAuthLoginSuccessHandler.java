package com.student.billhistory.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * After a successful Google login the browser is sent back to the React app
 * (the SPA then calls GET /api/auth/me with the session cookie).
 */
@Component
public class OAuthLoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    public OAuthLoginSuccessHandler(@Value("${app.oauth.frontend-url:http://localhost:5173}") String frontendUrl) {
        setDefaultTargetUrl(frontendUrl + "/?login=success");
        setAlwaysUseDefaultTargetUrl(true);
    }

    @Override
    protected void handle(HttpServletRequest request, HttpServletResponse response,
                          Authentication authentication) throws IOException {
        String targetUrl = determineTargetUrl(request, response, authentication);
        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }
}
