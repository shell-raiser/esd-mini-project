package com.student.billhistory.repository;

import com.student.billhistory.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for the {@code students} table ({@code Students} class of the UML diagram).
 */
@Repository
public interface StudentRepository extends JpaRepository<Student, String> {

    /** Lookup used by the login flow (username column is added by alter_bill_history.sql). */
    Optional<Student> findByUsername(String username);

    /** Links an OAuth account (app_users.email) to its student record. */
    Optional<Student> findByEmail(String email);
}
