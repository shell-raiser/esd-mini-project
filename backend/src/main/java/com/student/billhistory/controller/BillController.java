package com.student.billhistory.controller;

import com.student.billhistory.model.Bill;
import com.student.billhistory.model.Payment;
import com.student.billhistory.service.DataService;
import com.student.billhistory.service.ReceiptService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bills")
@CrossOrigin(origins = "*")
public class BillController {

    @Autowired
    private DataService dataService;

    @Autowired
    private ReceiptService receiptService;

    @GetMapping("/student/{studentId}")
    public ResponseEntity<List<Bill>> getAllBills(@PathVariable String studentId) {
        List<Bill> bills = dataService.getBillsByStudentId(studentId);
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/student/{studentId}/due")
    public ResponseEntity<List<Bill>> getDueBills(@PathVariable String studentId) {
        List<Bill> bills = dataService.getDueBills(studentId);
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/student/{studentId}/paid")
    public ResponseEntity<List<Bill>> getPaidBills(@PathVariable String studentId) {
        List<Bill> bills = dataService.getPaidBills(studentId);
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/{billId}")
    public ResponseEntity<Bill> getBillById(@PathVariable String billId) {
        Bill bill = dataService.getBillById(billId);
        if (bill != null) {
            return ResponseEntity.ok(bill);
        }
        return ResponseEntity.notFound().build();
    }

    @GetMapping("/{billId}/payments")
    public ResponseEntity<List<Payment>> getPaymentsByBillId(@PathVariable String billId) {
        List<Payment> payments = dataService.getPaymentsByBillId(billId);
        return ResponseEntity.ok(payments);
    }

    @GetMapping("/{billId}/receipt")
    public ResponseEntity<ByteArrayResource> downloadReceipt(@PathVariable String billId) {
        Bill bill = dataService.getBillById(billId);
        if (bill == null) {
            return ResponseEntity.notFound().build();
        }

        // Get student from the first payment or create a mock one
        // In real app, we'd get student from bill's studentId
        com.student.billhistory.model.Student student = new com.student.billhistory.model.Student();
        student.setId(bill.getStudentId());
        student.setName("John Doe");
        student.setEmail("john.doe@university.edu");
        student.setCourse("B.Tech Computer Science");

        byte[] pdfBytes = receiptService.generateReceipt(student, bill);

        ByteArrayResource resource = new ByteArrayResource(pdfBytes);
        String filename = "receipt_" + bill.getId() + ".pdf";

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .contentType(MediaType.APPLICATION_PDF)
            .contentLength(pdfBytes.length)
            .body(resource);
    }
}