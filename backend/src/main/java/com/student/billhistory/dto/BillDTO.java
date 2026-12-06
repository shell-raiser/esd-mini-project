package com.student.billhistory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * API view of a bill as rendered in "Student View Bill History".
 *
 * <p>{@code totalAmount} maps to {@code bills.amount}; {@code paidAmount}, {@code dueAmount}
 * and {@code status} are derived from the student's payments at read time - the database
 * stores only what the class diagram defines.</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BillDTO {
    private String id;
    private String studentId;
    private String description;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal dueAmount;
    private LocalDate dueDate;
    private BillStatus status;
    private List<PaymentDTO> payments;

    public enum BillStatus {
        DUE, PARTIALLY_PAID, PAID
    }
}
