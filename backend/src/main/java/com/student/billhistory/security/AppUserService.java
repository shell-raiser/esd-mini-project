package com.student.billhistory.security;

import com.student.billhistory.entity.AppUser;
import com.student.billhistory.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * RBAC core: decides which Google accounts may sign in and which role they get.
 *
 * <p>Deliverable requirement: "Google OAuth with RBAC. Each project must have
 * Admin and Normal User roles" and "Use separate email accounts for Admin and
 * Normal User login".</p>
 *
 * <ul>
 *   <li>{@code app.security.admin-emails} -> role ADMIN (shaileshuniv@gmail.com)</li>
 *   <li>{@code app.security.user-emails}  -> role USER  (shaileshunivpg@gmail.com)</li>
 *   <li>any other email -> sign-in is rejected (handled by the failure handler)</li>
 * </ul>
 */
@Service
public class AppUserService {

    private final AppUserRepository appUserRepository;
    private final Set<String> adminEmails;
    private final Set<String> userEmails;

    public AppUserService(AppUserRepository appUserRepository,
                          @Value("${app.security.admin-emails:}") String adminEmails,
                          @Value("${app.security.user-emails:}") String userEmails) {
        this.appUserRepository = appUserRepository;
        this.adminEmails = split(adminEmails);
        this.userEmails = split(userEmails);
    }

    private static Set<String> split(String commaSeparated) {
        return Arrays.stream((commaSeparated == null ? "" : commaSeparated).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
    }

    /** True when the email is on the admin or the normal-user allow-list. */
    public boolean isAllowed(String email) {
        String e = lower(email);
        return adminEmails.contains(e) || userEmails.contains(e);
    }

    /** Role for an allow-listed email (ADMIN wins over USER). */
    public AppUser.Role roleFor(String email) {
        return adminEmails.contains(lower(email)) ? AppUser.Role.ADMIN : AppUser.Role.USER;
    }

    /**
     * Create or refresh the app_users row after each successful Google login
     * (name/picture/last-login are refreshed, role re-derived from the whitelist).
     */
    @Transactional
    public AppUser upsertUser(String email, String fullName, String pictureUrl) {
        AppUser user = appUserRepository.findById(lower(email)).orElseGet(() -> {
            AppUser fresh = new AppUser();
            fresh.setEmail(lower(email));
            return fresh;
        });
        user.setFullName(fullName);
        user.setRole(roleFor(email));
        user.setPictureUrl(pictureUrl);
        user.setLastLoginAt(LocalDateTime.now());
        return appUserRepository.save(user);
    }

    @Transactional(readOnly = true)
    public AppUser getUser(String email) {
        return appUserRepository.findById(lower(email)).orElse(null);
    }

    public List<String> allowedEmails() {
        List<String> all = new java.util.ArrayList<>();
        all.addAll(adminEmails);
        all.addAll(userEmails);
        return all;
    }

    private static String lower(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }
}
