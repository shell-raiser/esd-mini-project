package com.student.billhistory.controller;

import com.student.billhistory.dto.BillDTO;
import com.student.billhistory.dto.PaymentDTO;
import com.student.billhistory.dto.StudentDTO;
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
    public ResponseEntity<List<BillDTO>> getAllBills(@PathVariable String studentId) {
        List<BillDTO> bills = dataService.getBillsByStudentId(studentId);
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/student/{studentId}/due")
    public ResponseEntity<List<BillDTO>> getDueBills(@PathVariable String studentId) {
        List<BillDTO> bills = dataService.getDueBills(studentId);
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/student/{studentId}/paid")
    public ResponseEntity<List<BillDTO>> getPaidBills(@PathVariable String studentId) {
        List<BillDTO> bills = dataService.getPaidBills(studentId);
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/{billId}")
    public ResponseEntity<BillDTO> getBillById(@PathVariable String billId) {
        BillDTO bill = dataService.getBillById(billId);
        if (bill != null) {
            return ResponseEntity.ok(bill);
        }
        return ResponseEntity.notFound().build();
    }

    @GetMapping("/{billId}/payments")
    public ResponseEntity<List<PaymentDTO>> getPaymentsByBillId(@PathVariable String billId) {
        List<PaymentDTO> payments = dataService.getPaymentsByBillId(billId);
        return ResponseEntity.ok(payments);
    }

    @GetMapping("/{billId}/receipt")
    public ResponseEntity<ByteArrayResource> downloadReceipt(@PathVariable String billId) {
        BillDTO bill = dataService.getBillById(billId);
        if (bill == null) {
            return ResponseEntity.notFound().build();
        }

        // Resolve the student the bill was issued to (Student_Bills join), no more hardcoded mock
        StudentDTO student = dataService.getStudentByBillId(billId);
        if (student == null) {
            return ResponseEntity.notFound().build();
        }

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