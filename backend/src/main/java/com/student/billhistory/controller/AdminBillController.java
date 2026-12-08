package com.student.billhistory.controller;

import com.student.billhistory.dto.AdminStudentDTO;
import com.student.billhistory.dto.AdminUserDTO;
import com.student.billhistory.dto.BillDTO;
import com.student.billhistory.entity.AppUser;
import com.student.billhistory.repository.AppUserRepository;
import com.student.billhistory.security.JwtTokenProvider;
import com.student.billhistory.service.DataService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * ADMIN-only endpoints (Spring Security: {@code /api/admin/**} requires
 * ROLE_ADMIN): bill overview, user list, and token/session banning.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminBillController {

    private final DataService dataService;
    private final AppUserRepository appUserRepository;
    private final JwtTokenProvider jwtTokenProvider;

    public AdminBillController(DataService dataService,
                               AppUserRepository appUserRepository,
                               JwtTokenProvider jwtTokenProvider) {
        this.dataService = dataService;
        this.appUserRepository = appUserRepository;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @GetMapping("/students")
    public List<AdminStudentDTO> students() {
        return dataService.listStudents();
    }

    @GetMapping("/bills")
    public List<BillDTO> allBills(@RequestParam(required = false) String studentId) {
        if (studentId == null || studentId.isBlank()) {
            return dataService.getAllBills();
        }
        return dataService.getBillsByStudentId(studentId.trim());
    }

    /** App users and their RBAC roles, for the admin session-management panel. */
    @GetMapping("/users")
    public List<AdminUserDTO> users() {
        return appUserRepository.findAll().stream()
                .sorted(Comparator.comparing(AppUser::getEmail))
                .map(u -> new AdminUserDTO(u.getEmail(), u.getFullName(), u.getRole(),
                        u.getTokenEpoch(), u.getLastLoginAt()))
                .toList();
    }

    /**
     * Ban every token currently issued to a user: bumps the user's epoch (so all
     * access tokens fail validation) and revokes all stored refresh tokens.
     */
    @PostMapping("/revoke/{email}")
    public Map<String, Object> revokeUser(@PathVariable String email) {
        String normalized = email.trim().toLowerCase();
        if (!appUserRepository.existsById(normalized)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + email);
        }
        jwtTokenProvider.revokeAllUserSessions(normalized);
        return Map.of("success", true, "message", "All tokens banned for " + normalized);
    }

    /** Ban one specific access token by adding its JTI to the blacklist. */
    @PostMapping("/tokens/blacklist")
    public Map<String, Object> blacklistToken(@RequestBody Map<String, String> body) {
        String token = body.get("token");
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "token is required");
        }
        if (!jwtTokenProvider.blacklistAccessToken(token, "admin ban")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or malformed token");
        }
        return Map.of("success", true, "message", "Token banned");
    }
}
