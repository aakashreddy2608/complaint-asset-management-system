package com.example.demo.controller;

import com.example.demo.dto.CreateUserRequest;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.ResetPasswordRequest;
import com.example.demo.dto.UpdateUserRequest;
import com.example.demo.dto.UserSummaryResponse;
import com.example.demo.model.enums.Role;
import com.example.demo.service.AdminUserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// URL-level access is restricted to ROLE_ADMIN in SecurityConfig (/api/admin/**). Covers
// User/Supervisor/Technician/Admin management uniformly through a role filter, rather than
// three duplicate controllers, since they're all the same identity model.
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<UserSummaryResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) String search) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), size, Sort.by(Sort.Direction.ASC, "username"));
        return ResponseEntity.ok(adminUserService.list(role, search, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserSummaryResponse> get(@PathVariable String id) {
        return ResponseEntity.ok(adminUserService.get(id));
    }

    @PostMapping
    public ResponseEntity<UserSummaryResponse> create(@Valid @RequestBody CreateUserRequest request,
                                                        Authentication authentication) {
        UserSummaryResponse response = adminUserService.create(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{id}/update")
    public ResponseEntity<UserSummaryResponse> update(@PathVariable String id,
                                                        @Valid @RequestBody UpdateUserRequest request,
                                                        Authentication authentication) {
        return ResponseEntity.ok(adminUserService.update(id, request, authentication.getName()));
    }

    @PostMapping("/{id}/toggle-active")
    public ResponseEntity<UserSummaryResponse> toggleActive(@PathVariable String id, Authentication authentication) {
        return ResponseEntity.ok(adminUserService.toggleActive(id, authentication.getName()));
    }

    @PostMapping("/{id}/reset-password")
    public ResponseEntity<Void> resetPassword(@PathVariable String id, @Valid @RequestBody ResetPasswordRequest request,
                                               Authentication authentication) {
        adminUserService.resetPassword(id, request, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
