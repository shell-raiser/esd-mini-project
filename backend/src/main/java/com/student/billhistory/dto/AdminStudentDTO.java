package com.student.billhistory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Student entry for the admin student picker ({@code GET /api/admin/students}).
 * Deliberately exposes only id/name/email - no login or personal data.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminStudentDTO {
    private String studentId;
    private String name;
    private String email;
}
