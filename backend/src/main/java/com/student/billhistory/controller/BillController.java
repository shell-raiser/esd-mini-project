package com.student.billhistory.controller;

import com.student.billhistory.dto.BillDTO;
import com.student.billhistory.dto.PaymentDTO;
import com.student.billhistory.dto.StudentDTO;
import com.student.billhistory.entity.AppUser;
import com.student.billhistory.entity.Student;
import com.student.billhistory.security.AppUserService;
import com.student.billhistory.service.DataService;
import com.student.billhistory.service.ReceiptService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Bill-history endpoints for the logged-in user.
 *
 * <p>RBAC: a USER can only ever see bills issued to the student record linked
 * to their Google account (students.email) - the studentId path variable was
 * removed so one user can never read another user's bills. An ADMIN may pass
 * {@code ?studentId=} to inspect any student, otherwise their own.</p>
 */
@RestController
@RequestMapping("/api/bills")
public class BillController {

    private final DataService dataService;
    private final AppUserService appUserService;
    private final ReceiptService receiptService;

    public BillController(DataService dataService,
                          AppUserService appUserService,
                          ReceiptService receiptService) {
        this.dataService = dataService;
        this.appUserService = appUserService;
        this.receiptService = receiptService;
    }

    @GetMapping("/me")
    public List<BillDTO> myBills(@RequestParam(required = false) String studentId) {
        return dataService.getBillsByStudentId(resolveTargetStudentId(studentId));
    }

    @GetMapping("/me/due")
    public List<BillDTO> myDueBills(@RequestParam(required = false) String studentId) {
        return dataService.getDueBills(resolveTargetStudentId(studentId));
    }

    @GetMapping("/me/paid")
    public List<BillDTO> myPaidBills(@RequestParam(required = false) String studentId) {
        return dataService.getPaidBills(resolveTargetStudentId(studentId));
    }

    @GetMapping("/{billId}")
    public BillDTO getBill(@PathVariable String billId) {
        requireBillAccess(billId);
        return dataService.getBillById(billId);
    }

    @GetMapping("/{billId}/payments")
    public List<PaymentDTO> getBillPayments(@PathVariable String billId) {
        requireBillAccess(billId);
        return dataService.getPaymentsByBillId(billId);
    }

    @GetMapping("/{billId}/receipt")
    public ResponseEntity<byte[]> downloadReceipt(@PathVariable String billId) {
        requireBillAccess(billId);

        BillDTO bill = dataService.getBillById(billId);
        StudentDTO student = dataService.getStudentByBillId(billId);
        byte[] pdfBytes = receiptService.generateReceipt(student, bill);

        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"receipt_" + bill.getId() + ".pdf\"")
                .header("Content-Type", "application/pdf")
                .body(pdfBytes);
    }

    // ---------------------------------------------------------------------
    // RBAC helpers
    // ---------------------------------------------------------------------

    private AppUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        // JWT auth (JwtAuthenticationFilter) puts the AppUser entity in the principal
        Object principal = authentication.getPrincipal();
        if (principal instanceof AppUser user) {
            return user;
        }

        // OAuth2 session auth (if re-enabled) puts the email in the token name
        if (authentication instanceof OAuth2AuthenticationToken oauth) {
            AppUser user = appUserService.getUser(oauth.getName());
            if (user != null) {
                return user;
            }
        }

        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }

    /**
     * Which student's bills may this request see? USERs are pinned to their own
     * student record; ADMINs may pass ?studentId=, falling back to their own.
     */
    private String resolveTargetStudentId(String requestedStudentId) {
        AppUser user = currentUser();

        if (user.getRole() == AppUser.Role.USER) {
            Student own = dataService.getStudentByEmail(user.getEmail());
            if (own == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No student profile is linked to your account. Please contact the administration.");
            }
            return own.getStudentId();
        }

        // ADMIN: optional ?studentId= filter, default = own student (if any)
        if (requestedStudentId != null && !requestedStudentId.isBlank()) {
            return requestedStudentId.trim();
        }
        Student own = dataService.getStudentByEmail(user.getEmail());
        if (own == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "This admin account has no linked student profile; pass ?studentId= to select one.");
        }
        return own.getStudentId();
    }

    /** USERs may only touch their own bills; 404 (not 403) hides existence. ADMINs may inspect all. */
    private void requireBillAccess(String billId) {
        AppUser user = currentUser();
        if (user.getRole() == AppUser.Role.ADMIN) {
            return;
        }
        Student own = dataService.getStudentByEmail(user.getEmail());
        if (own == null || !dataService.ownsBill(own.getStudentId(), billId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found");
        }
    }
}
