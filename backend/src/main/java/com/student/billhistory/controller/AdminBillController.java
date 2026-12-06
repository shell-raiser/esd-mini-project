package com.student.billhistory.controller;

import com.student.billhistory.dto.AdminStudentDTO;
import com.student.billhistory.dto.BillDTO;
import com.student.billhistory.service.DataService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * ADMIN-only endpoints (Spring Security: {@code /api/admin/**} requires
 * ROLE_ADMIN). Demonstrates the RBAC role split from the deliverables:
 * an admin can see every student's bills, a normal user cannot even reach
 * these endpoints (403).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminBillController {

    private final DataService dataService;

    public AdminBillController(DataService dataService) {
        this.dataService = dataService;
    }

    /** Student list for the admin "inspect student" picker. */
    @GetMapping("/students")
    public List<AdminStudentDTO> students() {
        return dataService.listStudents();
    }

    /** Every bill in the system, optionally filtered to one student. */
    @GetMapping("/bills")
    public List<BillDTO> allBills(@RequestParam(required = false) String studentId) {
        if (studentId == null || studentId.isBlank()) {
            return dataService.getAllBills();
        }
        return dataService.getBillsByStudentId(studentId.trim());
    }
}
