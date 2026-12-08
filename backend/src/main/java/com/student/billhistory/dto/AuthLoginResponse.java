package com.student.billhistory.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import com.student.billhistory.entity.AppUser;

/** Response body for POST /api/auth/login. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AuthLoginResponse {

    private boolean success;
    private String message;
    private UserInfo user;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserInfo {
        private String email;
        private String fullName;
        private AppUser.Role role;
        private String pictureUrl;
        private String studentId;
    }
}