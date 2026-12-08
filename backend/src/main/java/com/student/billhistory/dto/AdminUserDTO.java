package com.student.billhistory.dto;

import com.student.billhistory.entity.AppUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** App user as shown in the ADMIN console's session-management panel. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserDTO {
    private String email;
    private String name;
    private AppUser.Role role;
    private Integer tokenEpoch;
    private LocalDateTime lastLoginAt;
}
