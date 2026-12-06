package com.student.billhistory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * JPA entity for the {@code Student_Payment} class in the UML class diagram
 * (table: {@code student_payment}).
 *
 * <p>Each row is one payment transaction (installment) made by a student against a bill.
 * Both FKs of the class diagram are kept: {@code student_id} (who paid) and
 * {@code bill_id} (what was paid for).</p>
 *
 * <p>{@code payment_mode}, {@code transaction_id} and {@code receipt_number} are not in
 * the class diagram; they are required by the receipt/PDF feature and are added by
 * {@code database/alter_bill_history.sql}.</p>
 *
 * @see com.student.billhistory.repository.StudentPaymentRepository
 */
@Entity
@Table(name = "student_payment")
@Getter
@Setter
@NoArgsConstructor
public class StudentPayment {

    /** PK - class diagram: id (e.g. PAY001). */
    @Id
    @Column(name = "id", length = 20, nullable = false)
    private String id;

    /** Class diagram FK1: student_id - the paying student. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_student_payment_student"))
    private Student student;

    /** Class diagram FK2: bill_id - the bill the payment is made against. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_student_payment_bill"))
    private Bill bill;

    /** Class diagram: description - e.g. "Hostel fee installment 1". */
    @Column(name = "description", length = 255)
    private String description;

    /** Class diagram: amount paid in this transaction. */
    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    /** Class diagram: payment_date - when the payment happened. */
    @Column(name = "payment_date", nullable = false)
    private LocalDateTime paymentDate;

    /** Application-specific (receipt feature): Online / Card / UPI / Cash / ... */
    @Column(name = "payment_mode", length = 30)
    private String paymentMode;

    /** Application-specific (receipt feature): gateway transaction reference. */
    @Column(name = "transaction_id", length = 64)
    private String transactionId;

    /** Application-specific (receipt feature): printed receipt number (e.g. RCP001). */
    @Column(name = "receipt_number", length = 20, unique = true)
    private String receiptNumber;
}
