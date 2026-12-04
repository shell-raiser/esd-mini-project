package com.student.billhistory.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Student {
    private String id;
    private String username;
    private String password;
    private String name;
    private String email;
    private String course;
    private List<Bill> bills;
}