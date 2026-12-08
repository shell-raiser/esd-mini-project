package com.student.billhistory.security;

import com.student.billhistory.entity.AppUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * OIDC counterpart of {@link CustomOAuth2UserService}.
 *
 * <p>Our Google registration includes the {@code openid} scope, so Google returns
 * an ID token and Spring Security uses {@code OidcUserService} instead of the
 * plain OAuth2 userinfo service. Without this class, the principal name is
 * Google's numeric {@code sub} (e.g. 117874948470908939473), so
 * {@code OAuthLoginSuccessHandler} cannot find an app_users row by email.</p>
 *
 * <p>This service applies the same email allow-list/RBAC upsert and forces the
 * principal's name attribute to {@code email} so the rest of the app sees the
 * Google account email, regardless of which OAuth2 flow Spring chose.</p>
 */
@Service
@Slf4j
public class CustomOidcUserService extends OidcUserService {

    private final AppUserService appUserService;

    public CustomOidcUserService(AppUserService appUserService) {
        this.appUserService = appUserService;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);

        // Email comes from the ID token claims (email scope) or the userinfo endpoint
        String email = oidcUser.getIdToken().getEmail();
        if (email == null) {
            email = oidcUser.getEmail();
        }
        if (email == null) {
            log.warn("OIDC login had no email claim; claims: {}", oidcUser.getIdToken().getClaims().keySet());
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(CustomOAuth2UserService.MISSING_EMAIL,
                            "Google did not return an email address", null),
                    CustomOAuth2UserService.MISSING_EMAIL);
        }
        if (!appUserService.isAllowed(email)) {
            log.warn("OIDC login rejected for non-allow-listed email: {}", email);
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(CustomOAuth2UserService.EMAIL_NOT_ALLOWED,
                            "Email is not authorized to use this application", null),
                    CustomOAuth2UserService.EMAIL_NOT_ALLOWED);
        }

        String name = oidcUser.getFullName() != null ? oidcUser.getFullName() : oidcUser.getName();
        AppUser user = appUserService.upsertUser(email, name, oidcUser.getPicture());
        log.info("OIDC user upserted: {} (role={}, name={})", user.getEmail(), user.getRole(), name);

        Collection<GrantedAuthority> authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + user.getRole().name()),
                new SimpleGrantedAuthority("OIDC_USER"));

        // nameAttributeKey = "email" ensures OAuth2AuthenticationToken.getName() is the email
        return new DefaultOidcUser(authorities,
                oidcUser.getIdToken(), oidcUser.getUserInfo(), "email");
    }
}
