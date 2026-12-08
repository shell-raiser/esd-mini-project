package com.student.billhistory.repository;

import com.student.billhistory.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Repository for the {@code app_users} table (Google OAuth users + RBAC role).
 */
@Repository
public interface AppUserRepository extends JpaRepository<AppUser, String> {

    /**
     * Bump a user's session epoch. All access tokens issued with the previous
     * epoch become invalid immediately - the admin console's "revoke sessions" action.
     */
    @Modifying
    @Transactional
    @Query("UPDATE AppUser u SET u.tokenEpoch = u.tokenEpoch + 1 WHERE u.email = :email")
    int incrementTokenEpoch(@Param("email") String email);
}
