package com.student.billhistory.repository;

import com.student.billhistory.entity.Bill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for the {@code bills} table ({@code Bills} class of the UML diagram).
 * CRUD operations come from {@link JpaRepository}.
 */
@Repository
public interface BillRepository extends JpaRepository<Bill, String> {
}
