package com.student.billhistory.repository;

import com.student.billhistory.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for the {@code app_users} table (Google OAuth users + RBAC role).
 */
@Repository
public interface AppUserRepository extends JpaRepository<AppUser, String> {
}
