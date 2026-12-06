package com.student.billhistory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * API view of a student. Exposes a combined display name and never leaks the password.
 * Mapped from {@link com.student.billhistory.entity.Student} in the service layer.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StudentDTO {
    private String id;
    private String username;
    private String name;
    private String email;
    /** Program/domain label shown on the receipt (mapped from students.domain). */
    private String course;
    private List<BillDTO> bills;
}
