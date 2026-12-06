package com.student.billhistory.repository;

import com.student.billhistory.entity.StudentPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for the {@code student_payment} table ({@code Student_Payment} class of the
 * UML diagram) - one row per payment transaction/installment.
 */
@Repository
public interface StudentPaymentRepository extends JpaRepository<StudentPayment, String> {

    /** All payments made against a bill, in chronological order. */
    @Query("""
            SELECT p FROM StudentPayment p
            WHERE p.bill.id = :billId
            ORDER BY p.paymentDate ASC, p.id ASC
            """)
    List<StudentPayment> findAllForBill(@Param("billId") String billId);

    /**
     * Payments made by a specific student against a specific bill - mirrors the two FKs
     * of the Student_Payment class (student_id, bill_id).
     */
    @Query("""
            SELECT p FROM StudentPayment p
            WHERE p.student.studentId = :studentId AND p.bill.id = :billId
            ORDER BY p.paymentDate ASC, p.id ASC
            """)
    List<StudentPayment> findAllForStudentAndBill(@Param("studentId") String studentId,
                                                  @Param("billId") String billId);
}
