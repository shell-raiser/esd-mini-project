package com.student.billhistory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * JPA entity for the {@code Bills} class in the UML class diagram (table: {@code bills}).
 *
 * <p>Paid / due amounts and the payment status are <b>not</b> persisted: they are derived
 * from the {@code student_payment} rows and computed in the service layer
 * ({@code DataService#toBillDto}), keeping the stored schema free of redundant data.</p>
 *
 * <p>Bills are linked to students through the {@code student_bills} join table
 * ({@link StudentBill}), exactly as modeled in the class diagram.</p>
 *
 * @see com.student.billhistory.repository.BillRepository
 */
@Entity
@Table(name = "bills")
@Getter
@Setter
@NoArgsConstructor
public class Bill {

    /** PK - class diagram: id (e.g. BILL001). */
    @Id
    @Column(name = "id", length = 20, nullable = false)
    private String id;

    /** Class diagram: description. */
    @Column(name = "description", nullable = false, length = 255)
    private String description;

    /** Class diagram: amount - total bill amount. */
    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    /** Class diagram: bill_date - date the bill was raised. */
    @Column(name = "bill_date")
    private LocalDate billDate;

    /** Class diagram: deadline - payment due date. */
    @Column(name = "deadline")
    private LocalDate deadline;
}
