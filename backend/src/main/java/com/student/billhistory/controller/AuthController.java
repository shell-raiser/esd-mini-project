package com.student.billhistory.controller;

import com.student.billhistory.dto.AuthMeResponse;
import com.student.billhistory.entity.AppUser;
import com.student.billhistory.entity.Student;
import com.student.billhistory.security.AppUserService;
import com.student.billhistory.service.DataService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Session introspection + logout for the Google OAuth2 flow.
 *
 * <ul>
 *   <li>{@code GET  /api/auth/me}     - who is logged in, which RBAC role, linked student</li>
 *   <li>{@code POST /api/auth/logout} - destroys the server session</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AppUserService appUserService;
    private final DataService dataService;

    public AuthController(AppUserService appUserService, DataService dataService) {
        this.appUserService = appUserService;
        this.dataService = dataService;
    }

    @GetMapping("/me")
    public AuthMeResponse me() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof OAuth2AuthenticationToken oauth)) {
            return AuthMeResponse.anonymous();
        }

        String email = oauth.getName(); // name attribute key is "email" (see CustomOAuth2UserService)
        AppUser user = appUserService.getUser(email);
        if (user == null) {
            return AuthMeResponse.anonymous();
        }

        Student student = dataService.getStudentByEmail(email);
        return new AuthMeResponse(
                true,
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getPictureUrl(),
                student == null ? null : student.getStudentId());
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null) {
            new SecurityContextLogoutHandler().logout(request, response, authentication);
        }
        return Map.of("success", true, "message", "Logged out");
    }
}
