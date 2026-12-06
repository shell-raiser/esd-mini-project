package com.student.billhistory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * JPA entity for the {@code Students} class in the UML class diagram.
 *
 * <p>Columns {@code domain}, {@code specialisation} and {@code placement_id} mirror the
 * FK associations of the class diagram, but the target tables (Domains, Specialisation,
 * Placement) are out of scope for the "Student View Bill History" feature, so no FK
 * constraints are created yet.</p>
 *
 * <p>{@code username} and {@code password} are application-specific columns required by
 * the login flow; they are not part of the class diagram and are added by
 * {@code database/alter_bill_history.sql}.</p>
 *
 * @see com.student.billhistory.repository.StudentRepository
 */
@Entity
@Table(name = "students")
@Getter
@Setter
@NoArgsConstructor
public class Student {

    /** PK - class diagram: student_id. Kept as a natural key (e.g. STU001). */
    @Id
    @Column(name = "student_id", length = 20, nullable = false)
    private String studentId;

    /** Class diagram: roll_number (unique, not null). */
    @Column(name = "roll_number", nullable = false, unique = true, length = 20)
    private String rollNumber;

    /** Class diagram: first_name. */
    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    /** Class diagram: last_name. */
    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    /** Class diagram: email (unique, not null). */
    @Column(name = "email", nullable = false, unique = true, length = 100)
    private String email;

    /** Class diagram: photograph_path. */
    @Column(name = "photograph_path", length = 255)
    private String photographPath;

    /** Class diagram: cgpa (0.00 - 10.00, CHECK enforced in the schema). */
    @Column(name = "cgpa", precision = 4, scale = 2)
    private BigDecimal cgpa;

    /** Class diagram: total_credits. */
    @Column(name = "total_credits")
    private Integer totalCredits;

    /** Class diagram: graduation_year. */
    @Column(name = "graduation_year")
    private Integer graduationYear;

    /** Class diagram FK: domain - reserved for the Domains module (out of scope). */
    @Column(name = "domain", length = 20)
    private String domain;

    /** Class diagram FK: specialisation - reserved for the Specialisation module (out of scope). */
    @Column(name = "specialisation", length = 20)
    private String specialisation;

    /** Class diagram FK: placement_id - reserved for the Placement module (out of scope). */
    @Column(name = "placement_id", length = 20)
    private String placementId;

    /** Application-specific: login id (added by alter script, not in the class diagram). */
    @Column(name = "username", nullable = false, unique = true, length = 50)
    private String username;

    /** Application-specific: login secret, plain text for this mini project. */
    @Column(name = "password", nullable = false, length = 100)
    private String password;
}
