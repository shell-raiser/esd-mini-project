package com.student.billhistory.dto;

import com.student.billhistory.entity.AppUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response of {@code GET /api/auth/me} - who is logged in and with which role.
 * {@code authenticated=false} is returned for anonymous callers so the SPA can
 * decide to show the login screen.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthMeResponse {
    private boolean authenticated;
    private String email;
    private String name;
    private AppUser.Role role;
    private String pictureUrl;
    /** Student record linked to this account (students.email); null for admins without one. */
    private String studentId;

    public static AuthMeResponse anonymous() {
        return new AuthMeResponse(false, null, null, null, null, null);
    }
}
