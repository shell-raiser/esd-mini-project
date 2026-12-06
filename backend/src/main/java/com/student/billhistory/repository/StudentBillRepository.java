package com.student.billhistory.repository;

import com.student.billhistory.entity.StudentBill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for the {@code student_bills} join table ({@code Student_Bills} class of
 * the UML diagram) that resolves the Students &lt;-&gt; Bills many-to-many association.
 */
@Repository
public interface StudentBillRepository extends JpaRepository<StudentBill, Long> {

    /**
     * All bills issued to a student, with the bill eagerly fetched (avoids N+1 queries),
     * ordered by payment deadline (earliest first).
     */
    @Query("""
            SELECT sb FROM StudentBill sb
            JOIN FETCH sb.bill
            WHERE sb.student.studentId = :studentId
            ORDER BY sb.bill.deadline ASC, sb.id ASC
            """)
    List<StudentBill> findAllForStudent(@Param("studentId") String studentId);

    /** First student a given bill was issued to (bills are 1-student scoped in this feature). */
    Optional<StudentBill> findFirstByBill_IdOrderByIdAsc(String billId);
}
