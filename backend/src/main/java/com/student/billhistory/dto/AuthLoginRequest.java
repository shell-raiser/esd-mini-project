package com.student.billhistory.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Request body for POST /api/auth/login - accepts JWT from OAuth redirect. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AuthLoginRequest {
    private String token;
}