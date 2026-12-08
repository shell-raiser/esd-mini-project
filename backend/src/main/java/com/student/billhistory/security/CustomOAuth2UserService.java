package com.student.billhistory.security;

import com.student.billhistory.entity.AppUser;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Loads the Google profile during OAuth2 login and enforces the RBAC email
 * allow-list. Emails that are not allow-listed make the login fail with a
 * clean redirect to the SPA (error=not_authorized) instead of a 500.
 */
@Service
@Slf4j
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    public static final String EMAIL_NOT_ALLOWED = "email_not_allowed";
    public static final String MISSING_EMAIL = "missing_email";

    private final AppUserService appUserService;

    public CustomOAuth2UserService(AppUserService appUserService) {
        this.appUserService = appUserService;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User googleUser = super.loadUser(userRequest);
        Map<String, Object> attributes = googleUser.getAttributes();

        String email = str(attributes.get("email"));
        if (email == null) {
            log.warn("OAuth2 userinfo response had no email attribute: {}", attributes.keySet());
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(MISSING_EMAIL, "Google did not return an email address", null),
                    MISSING_EMAIL);
        }
        if (!appUserService.isAllowed(email)) {
            // Non-happy path: the Google account is not one of the two demo accounts.
            log.warn("OAuth2 login rejected for non-allow-listed email: {}", email);
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(EMAIL_NOT_ALLOWED, "Email is not authorized to use this application", null),
                    EMAIL_NOT_ALLOWED);
        }

        String name = str(attributes.get("name"));
        String picture = str(attributes.get("picture"));

        // Persist/refresh the user and its RBAC role, then expose the role as an authority
        AppUser user = appUserService.upsertUser(email, name, picture);
        log.info("OAuth2 user upserted: {} (role={}, name={})", user.getEmail(), user.getRole(), name);
        Collection<GrantedAuthority> authorities =
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));

        return new DefaultOAuth2User(authorities, attributes, "email");
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }
}
