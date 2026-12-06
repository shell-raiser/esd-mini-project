package com.student.billhistory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * API view of a single payment installment, mapped from
 * {@link com.student.billhistory.entity.StudentPayment}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaymentDTO {
    private String id;
    private String billId;
    private BigDecimal amount;
    private LocalDateTime paymentDate;
    private String paymentMode;
    private String transactionId;
    private String receiptNumber;
}
