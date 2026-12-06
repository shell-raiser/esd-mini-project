package com.student.billhistory.service;

import com.student.billhistory.dto.AdminStudentDTO;
import com.student.billhistory.dto.BillDTO;
import com.student.billhistory.dto.PaymentDTO;
import com.student.billhistory.dto.StudentDTO;
import com.student.billhistory.entity.AppUser;
import com.student.billhistory.entity.Bill;
import com.student.billhistory.entity.Student;
import com.student.billhistory.entity.StudentBill;
import com.student.billhistory.entity.StudentPayment;
import com.student.billhistory.repository.AppUserRepository;
import com.student.billhistory.repository.BillRepository;
import com.student.billhistory.repository.StudentBillRepository;
import com.student.billhistory.repository.StudentPaymentRepository;
import com.student.billhistory.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bill-history business logic backed by the MySQL schema (see database/ create/alter/insert
 * scripts). All data previously held in in-memory maps now lives in the database and is
 * accessed through the Spring Data JPA repositories.
 *
 * <p>Derived values (paid amount, due amount, bill status) are computed here from the
 * {@code student_payment} rows, so the database stores only what the class diagram defines.</p>
 *
 * <p>Access is RBAC-aware: normal users only ever see bills issued to the student
 * record linked to their Google account (students.email), admins can inspect any
 * student's bills.</p>
 */
@Service
public class DataService {

    private final StudentRepository studentRepository;
    private final BillRepository billRepository;
    private final StudentBillRepository studentBillRepository;
    private final StudentPaymentRepository studentPaymentRepository;
    private final AppUserRepository appUserRepository;

    public DataService(StudentRepository studentRepository,
                       BillRepository billRepository,
                       StudentBillRepository studentBillRepository,
                       StudentPaymentRepository studentPaymentRepository,
                       AppUserRepository appUserRepository) {
        this.studentRepository = studentRepository;
        this.billRepository = billRepository;
        this.studentBillRepository = studentBillRepository;
        this.studentPaymentRepository = studentPaymentRepository;
        this.appUserRepository = appUserRepository;
    }

    // ---------------------------------------------------------------------
    // OAuth user / RBAC helpers
    // ---------------------------------------------------------------------

    /** Student record linked to a Google account via students.email. */
    @Transactional(readOnly = true)
    public Student getStudentByEmail(String email) {
        return studentRepository.findByEmail(email).orElse(null);
    }

    /** True when the bill was issued to this student (RBAC ownership check). */
    @Transactional(readOnly = true)
    public boolean ownsBill(String studentId, String billId) {
        return studentId != null && studentBillRepository.existsForStudent(studentId, billId);
    }

    /** ADMIN overview: every issued bill across all students. */
    @Transactional(readOnly = true)
    public List<BillDTO> getAllBills() {
        return studentBillRepository.findAllWithStudentAndBill().stream()
                .map(link -> toBillDto(link.getBill(), link.getStudent().getStudentId()))
                .toList();
    }

    /** ADMIN student picker: all student profiles (id/name/email only). */
    @Transactional(readOnly = true)
    public List<AdminStudentDTO> listStudents() {
        return studentRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(Student::getStudentId))
                .map(s -> new AdminStudentDTO(s.getStudentId(),
                        s.getFirstName() + " " + s.getLastName(), s.getEmail()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AppUser getAppUser(String email) {
        return appUserRepository.findById(email).orElse(null);
    }

    // ---------------------------------------------------------------------
    // Student queries
    // ---------------------------------------------------------------------

    /** The student a bill was issued to (via the Student_Bills join table). */
    @Transactional(readOnly = true)
    public StudentDTO getStudentByBillId(String billId) {
        return studentBillRepository.findFirstByBill_IdOrderByIdAsc(billId)
                .map(StudentBill::getStudent)
                .map(this::toStudentDto)
                .orElse(null);
    }

    // ---------------------------------------------------------------------
    // Bill queries
    // ---------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<BillDTO> getBillsByStudentId(String studentId) {
        return studentBillRepository.findAllForStudent(studentId).stream()
                .map(link -> toBillDto(link.getBill(), studentId))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BillDTO> getDueBills(String studentId) {
        return getBillsByStudentId(studentId).stream()
                .filter(bill -> bill.getStatus() == BillDTO.BillStatus.DUE)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BillDTO> getPaidBills(String studentId) {
        return getBillsByStudentId(studentId).stream()
                .filter(bill -> bill.getStatus() != BillDTO.BillStatus.DUE)
                .toList();
    }

    @Transactional(readOnly = true)
    public BillDTO getBillById(String billId) {
        return billRepository.findById(billId)
                .map(bill -> toBillDto(bill, resolveStudentId(billId)))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<PaymentDTO> getPaymentsByBillId(String billId) {
        return studentPaymentRepository.findAllForBill(billId).stream()
                .map(this::toPaymentDto)
                .toList();
    }

    // ---------------------------------------------------------------------
    // Entity -> DTO mapping
    // ---------------------------------------------------------------------

    private String resolveStudentId(String billId) {
        return studentBillRepository.findFirstByBill_IdOrderByIdAsc(billId)
                .map(link -> link.getStudent().getStudentId())
                .orElse(null);
    }

    private BillDTO toBillDto(Bill bill, String studentId) {
        // Payments are scoped by (student, bill) exactly like the Student_Payment FKs.
        List<PaymentDTO> payments = (studentId != null
                ? studentPaymentRepository.findAllForStudentAndBill(studentId, bill.getId())
                : studentPaymentRepository.findAllForBill(bill.getId()))
                .stream()
                .map(this::toPaymentDto)
                .toList();

        BigDecimal total = bill.getAmount();
        BigDecimal paid = payments.stream()
                .map(PaymentDTO::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal due = total.subtract(paid);

        BillDTO dto = new BillDTO();
        dto.setId(bill.getId());
        dto.setStudentId(studentId);
        dto.setDescription(bill.getDescription());
        dto.setTotalAmount(total);
        dto.setPaidAmount(paid);
        dto.setDueAmount(due);
        dto.setDueDate(bill.getDeadline());
        dto.setStatus(deriveStatus(paid, due));
        dto.setPayments(payments);
        return dto;
    }

    private BillDTO.BillStatus deriveStatus(BigDecimal paid, BigDecimal due) {
        if (paid.signum() == 0) {
            return BillDTO.BillStatus.DUE;
        }
        return due.signum() <= 0 ? BillDTO.BillStatus.PAID : BillDTO.BillStatus.PARTIALLY_PAID;
    }

    private PaymentDTO toPaymentDto(StudentPayment payment) {
        return new PaymentDTO(
                payment.getId(),
                payment.getBill().getId(),
                payment.getAmount(),
                payment.getPaymentDate(),
                payment.getPaymentMode(),
                payment.getTransactionId(),
                payment.getReceiptNumber());
    }

    private StudentDTO toStudentDto(Student student) {
        StudentDTO dto = new StudentDTO();
        dto.setId(student.getStudentId());
        dto.setUsername(student.getUsername());
        dto.setName(student.getFirstName() + " " + student.getLastName());
        dto.setEmail(student.getEmail());
        dto.setCourse(student.getDomain());
        return dto;
    }
}
