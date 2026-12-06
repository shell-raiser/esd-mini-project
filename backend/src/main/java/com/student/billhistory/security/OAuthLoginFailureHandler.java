package com.student.billhistory.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

/**
 * Non-happy path for login: wrong Google account (not allow-listed), user
 * cancelling the consent screen, or Google reporting an error. The user is
 * redirected back to the SPA with a reason code instead of getting a 500.
 */
@Component
public class OAuthLoginFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    private final String failureRedirectUrl;

    public OAuthLoginFailureHandler(@Value("${app.oauth.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.failureRedirectUrl = frontendUrl + "/";
        setDefaultFailureUrl(failureRedirectUrl + "?error=login_failed");
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String code = CustomOAuth2UserService.EMAIL_NOT_ALLOWED.equals(exception.getMessage())
                ? "not_authorized"
                : "login_failed";

        String targetUrl = UriComponentsBuilder.fromUriString(failureRedirectUrl)
                .queryParam("error", code)
                .build().toUriString();
        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }
}
