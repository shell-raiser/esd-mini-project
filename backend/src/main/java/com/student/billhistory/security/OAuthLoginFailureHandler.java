package com.student.billhistory.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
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
@Slf4j
public class OAuthLoginFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    private final String failureRedirectUrl;

    public OAuthLoginFailureHandler(@Value("${app.oauth.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.failureRedirectUrl = frontendUrl + "/";
        setDefaultFailureUrl(failureRedirectUrl + "?error=login_failed");
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String errorCode = exception instanceof OAuth2AuthenticationException oauthEx
                ? oauthEx.getError().getErrorCode()
                : "login_failed";
        String code = CustomOAuth2UserService.EMAIL_NOT_ALLOWED.equals(errorCode)
                ? "not_authorized"
                : (CustomOAuth2UserService.MISSING_EMAIL.equals(errorCode) ? "missing_email" : "login_failed");

        String detail = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        if (detail.length() > 180) {
            detail = detail.substring(0, 180);
        }
        log.warn("Google OAuth login failed [{}]: {}", errorCode, detail);

        String targetUrl = UriComponentsBuilder.fromUriString(failureRedirectUrl)
                .queryParam("error", code)
                .queryParam("reason", errorCode + ": " + detail)
                .build().toUriString();
        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }
}
