package com.student.billhistory.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Payment {
    private String id;
    private String billId;
    private BigDecimal amount;
    private LocalDateTime paymentDate;
    private String paymentMode;
    private String transactionId;
    private String receiptNumber;
}