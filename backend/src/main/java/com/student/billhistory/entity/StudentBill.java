package com.student.billhistory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * JPA entity for the {@code Student_Bills} class in the UML class diagram
 * (table: {@code student_bills}).
 *
 * <p>Resolve-join for the many-to-many association between {@code Students} and
 * {@code Bills}: a student is issued a bill, and the pair (student_id, bill_id) is
 * unique so a bill cannot be assigned twice to the same student.</p>
 *
 * @see com.student.billhistory.repository.StudentBillRepository
 */
@Entity
@Table(
        name = "student_bills",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_student_bills_student_bill",
                columnNames = {"student_id", "bill_id"})
)
@Getter
@Setter
@NoArgsConstructor
public class StudentBill {

    /** Surrogate PK - class diagram: id (auto increment). */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    /** Class diagram FK1: student_id - the student the bill was issued to. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_student_bills_student"))
    private Student student;

    /** Class diagram FK2: bill_id - the issued bill. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_student_bills_bill"))
    private Bill bill;
}
