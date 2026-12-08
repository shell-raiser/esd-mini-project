package com.student.billhistory.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Response body for POST /api/auth/refresh - returns new access token + refresh token. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RefreshTokenResponse {
    private boolean success;
    private String message;
    private String accessToken;
    private String refreshToken;
    private String role;
    private String studentId;

    public RefreshTokenResponse(boolean success, String message, String accessToken, String refreshToken, String role, String studentId) {
        this.success = success;
        this.message = message;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.role = role;
        this.studentId = studentId;
    }
}