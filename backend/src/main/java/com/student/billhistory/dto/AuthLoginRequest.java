package com.student.billhistory.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Request body for POST /api/auth/login - accepts access token + refresh token from OAuth redirect. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AuthLoginRequest {
    private String accessToken;
    private String refreshToken;
}