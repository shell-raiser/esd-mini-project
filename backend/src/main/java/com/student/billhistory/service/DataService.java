package com.student.billhistory.service;

import com.student.billhistory.model.AuthRequest;
import com.student.billhistory.model.AuthResponse;
import com.student.billhistory.model.Bill;
import com.student.billhistory.model.Payment;
import com.student.billhistory.model.Student;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class DataService {
    
    private final Map<String, Student> students = new HashMap<>();
    private final Map<String, Bill> bills = new HashMap<>();
    private final Map<String, List<Payment>> billPayments = new HashMap<>();

    @PostConstruct
    public void init() {
        // Create sample student
        Student student = new Student();
        student.setId("STU001");
        student.setUsername("student1");
        student.setPassword("password123");
        student.setName("John Doe");
        student.setEmail("john.doe@university.edu");
        student.setCourse("B.Tech Computer Science");
        students.put(student.getUsername(), student);

        // Create sample bills with payments
        createSampleBills(student.getId());
    }

    private void createSampleBills(String studentId) {
        // Bill 1: Due bill (Semester Fee)
        Bill bill1 = new Bill();
        bill1.setId("BILL001");
        bill1.setStudentId(studentId);
        bill1.setDescription("Semester 3 Tuition Fee");
        bill1.setTotalAmount(new BigDecimal("50000.00"));
        bill1.setPaidAmount(BigDecimal.ZERO);
        bill1.setDueAmount(new BigDecimal("50000.00"));
        bill1.setDueDate(LocalDate.of(2024, 12, 15));
        bill1.setStatus(Bill.BillStatus.DUE);
        bill1.setPayments(new ArrayList<>());
        bills.put(bill1.getId(), bill1);

        // Bill 2: Partially paid with installments (Hostel Fee)
        Bill bill2 = new Bill();
        bill2.setId("BILL002");
        bill2.setStudentId(studentId);
        bill2.setDescription("Hostel Fee - Academic Year 2024-25");
        bill2.setTotalAmount(new BigDecimal("30000.00"));
        bill2.setPaidAmount(new BigDecimal("18000.00"));
        bill2.setDueAmount(new BigDecimal("12000.00"));
        bill2.setDueDate(LocalDate.of(2024, 11, 30));
        bill2.setStatus(Bill.BillStatus.PARTIALLY_PAID);
        
        List<Payment> payments2 = new ArrayList<>();
        payments2.add(new Payment("PAY001", bill2.getId(), new BigDecimal("10000.00"), 
            LocalDateTime.of(2024, 8, 15, 10, 30), "Online", "TXN001", "RCP001"));
        payments2.add(new Payment("PAY002", bill2.getId(), new BigDecimal("8000.00"), 
            LocalDateTime.of(2024, 9, 20, 14, 45), "Card", "TXN002", "RCP002"));
        bill2.setPayments(payments2);
        billPayments.put(bill2.getId(), payments2);
        bills.put(bill2.getId(), bill2);

        // Bill 3: Fully paid with installments (Exam Fee)
        Bill bill3 = new Bill();
        bill3.setId("BILL003");
        bill3.setStudentId(studentId);
        bill3.setDescription("Semester 2 Exam Fee");
        bill3.setTotalAmount(new BigDecimal("5000.00"));
        bill3.setPaidAmount(new BigDecimal("5000.00"));
        bill3.setDueAmount(BigDecimal.ZERO);
        bill3.setDueDate(LocalDate.of(2024, 5, 15));
        bill3.setStatus(Bill.BillStatus.PAID);
        
        List<Payment> payments3 = new ArrayList<>();
        payments3.add(new Payment("PAY003", bill3.getId(), new BigDecimal("3000.00"), 
            LocalDateTime.of(2024, 4, 10, 9, 15), "UPI", "TXN003", "RCP003"));
        payments3.add(new Payment("PAY004", bill3.getId(), new BigDecimal("2000.00"), 
            LocalDateTime.of(2024, 5, 5, 16, 20), "Cash", "TXN004", "RCP004"));
        bill3.setPayments(payments3);
        billPayments.put(bill3.getId(), payments3);
        bills.put(bill3.getId(), bill3);

        // Bill 4: Fully paid single payment (Library Fine)
        Bill bill4 = new Bill();
        bill4.setId("BILL004");
        bill4.setStudentId(studentId);
        bill4.setDescription("Library Fine - Late Return");
        bill4.setTotalAmount(new BigDecimal("500.00"));
        bill4.setPaidAmount(new BigDecimal("500.00"));
        bill4.setDueAmount(BigDecimal.ZERO);
        bill4.setDueDate(LocalDate.of(2024, 3, 10));
        bill4.setStatus(Bill.BillStatus.PAID);
        
        List<Payment> payments4 = new ArrayList<>();
        payments4.add(new Payment("PAY005", bill4.getId(), new BigDecimal("500.00"), 
            LocalDateTime.of(2024, 3, 5, 11, 0), "Card", "TXN005", "RCP005"));
        bill4.setPayments(payments4);
        billPayments.put(bill4.getId(), payments4);
        bills.put(bill4.getId(), bill4);

        // Assign bills to student
        Student student = students.get("student1");
        student.setBills(new ArrayList<>(bills.values()));
    }

    public Student getStudentByUsername(String username) {
        return students.get(username);
    }

    public AuthResponse authenticate(AuthRequest request) {
        Student student = students.get(request.getUsername());
        if (student != null && student.getPassword().equals(request.getPassword())) {
            return new AuthResponse(true, "Login successful", student.getId(), student.getName());
        }
        return new AuthResponse(false, "Invalid credentials", null, null);
    }

    public List<Bill> getBillsByStudentId(String studentId) {
        return bills.values().stream()
            .filter(bill -> bill.getStudentId().equals(studentId))
            .toList();
    }

    public List<Bill> getDueBills(String studentId) {
        return bills.values().stream()
            .filter(bill -> bill.getStudentId().equals(studentId) 
                && bill.getStatus() == Bill.BillStatus.DUE)
            .toList();
    }

    public List<Bill> getPaidBills(String studentId) {
        return bills.values().stream()
            .filter(bill -> bill.getStudentId().equals(studentId) 
                && bill.getStatus() != Bill.BillStatus.DUE)
            .toList();
    }

    public Bill getBillById(String billId) {
        return bills.get(billId);
    }

    public List<Payment> getPaymentsByBillId(String billId) {
        return billPayments.getOrDefault(billId, new ArrayList<>());
    }
}