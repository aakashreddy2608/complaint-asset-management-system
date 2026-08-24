package com.example.demo.service;

import com.example.demo.dto.CreateUserRequest;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.ResetPasswordRequest;
import com.example.demo.dto.UpdateUserRequest;
import com.example.demo.dto.UserSummaryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Department;
import com.example.demo.model.User;
import com.example.demo.model.enums.Role;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * System-wide user management (covers USER/SUPERVISOR/TECHNICIAN/ADMIN uniformly through the
 * same identity model and a role filter, rather than three near-duplicate CRUD services - this
 * is the same secure identity system every role already authenticates through).
 */
@Service
public class AdminUserService {

    private static final String ENTITY_TYPE = "USER";

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final MongoTemplate mongoTemplate;
    private final AuditLogService auditLogService;

    public AdminUserService(UserRepository userRepository, DepartmentRepository departmentRepository,
                             PasswordEncoder passwordEncoder, MongoTemplate mongoTemplate,
                             AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.mongoTemplate = mongoTemplate;
        this.auditLogService = auditLogService;
    }

    public PagedResponse<UserSummaryResponse> list(Role roleFilter, String search, Pageable pageable) {
        List<Criteria> clauses = new java.util.ArrayList<>();
        if (roleFilter != null) {
            clauses.add(Criteria.where("role").is(roleFilter));
        }
        if (StringUtils.hasText(search)) {
            String pattern = java.util.regex.Pattern.quote(search.trim());
            clauses.add(new Criteria().orOperator(
                    Criteria.where("username").regex(pattern, "i"),
                    Criteria.where("name").regex(pattern, "i"),
                    Criteria.where("email").regex(pattern, "i")));
        }

        Query countQuery = new Query();
        if (!clauses.isEmpty()) {
            countQuery.addCriteria(new Criteria().andOperator(clauses.toArray(new Criteria[0])));
        }
        long total = mongoTemplate.count(countQuery, User.class);

        Query pageQuery = Query.of(countQuery).with(pageable);
        List<User> users = mongoTemplate.find(pageQuery, User.class);

        List<UserSummaryResponse> content = users.stream().map(this::toSummary).collect(Collectors.toList());
        int totalPages = pageable.getPageSize() == 0 ? 1 : (int) Math.ceil((double) total / pageable.getPageSize());
        return new PagedResponse<>(content, pageable.getPageNumber(), pageable.getPageSize(), total, totalPages);
    }

    public UserSummaryResponse get(String id) {
        return toSummary(requireUser(id));
    }

    public UserSummaryResponse create(CreateUserRequest request, String performedByUsername) {
        if (userRepository.findByUsername(request.getUsername()).isPresent()) {
            throw new TicketValidationException("Username is already in use");
        }
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new TicketValidationException("Email is already in use");
        }

        User performer = requireUserByUsername(performedByUsername);

        User user = new User();
        user.setUsername(request.getUsername().trim());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setName(request.getName().trim());
        user.setEmail(request.getEmail().trim());
        user.setPhone(request.getPhone());
        user.setRole(request.getRole());
        user.setLocation(request.getLocation());
        user.setActive(true);
        applyDepartment(user, request.getDepartmentId());

        Instant now = Instant.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        User saved = userRepository.save(user);
        auditLogService.record("USER_CREATED", ENTITY_TYPE, saved.getId(), null,
                saved.getUsername() + " (" + saved.getRole() + ")", null, performer);

        return toSummary(saved);
    }

    public UserSummaryResponse update(String id, UpdateUserRequest request, String performedByUsername) {
        User user = requireUser(id);
        User performer = requireUserByUsername(performedByUsername);

        userRepository.findByEmail(request.getEmail()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new TicketValidationException("Email is already in use");
            }
        });

        Role previousRole = user.getRole();
        boolean previousActive = user.isActive();

        user.setName(request.getName().trim());
        user.setEmail(request.getEmail().trim());
        user.setPhone(request.getPhone());
        user.setRole(request.getRole());
        user.setLocation(request.getLocation());
        user.setActive(request.isActive());
        applyDepartment(user, request.getDepartmentId());
        user.setUpdatedAt(Instant.now());

        User saved = userRepository.save(user);

        if (previousRole != saved.getRole()) {
            auditLogService.record("ROLE_CHANGED", ENTITY_TYPE, saved.getId(),
                    previousRole == null ? null : previousRole.name(), saved.getRole().name(), null, performer);
        }
        if (previousActive != saved.isActive()) {
            auditLogService.record(saved.isActive() ? "USER_ACTIVATED" : "USER_DEACTIVATED", ENTITY_TYPE,
                    saved.getId(), String.valueOf(previousActive), String.valueOf(saved.isActive()), null, performer);
        }
        auditLogService.record("USER_UPDATED", ENTITY_TYPE, saved.getId(), null, null,
                "Profile fields updated", performer);

        return toSummary(saved);
    }

    public UserSummaryResponse toggleActive(String id, String performedByUsername) {
        User user = requireUser(id);
        User performer = requireUserByUsername(performedByUsername);

        boolean newActive = !user.isActive();
        user.setActive(newActive);
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);

        auditLogService.record(newActive ? "USER_ACTIVATED" : "USER_DEACTIVATED", ENTITY_TYPE, saved.getId(),
                String.valueOf(!newActive), String.valueOf(newActive), null, performer);

        return toSummary(saved);
    }

    public void resetPassword(String id, ResetPasswordRequest request, String performedByUsername) {
        User user = requireUser(id);
        User performer = requireUserByUsername(performedByUsername);

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        auditLogService.record("PASSWORD_RESET", ENTITY_TYPE, user.getId(), null, null,
                "Password reset by administrator", performer);
    }

    private void applyDepartment(User user, String departmentId) {
        if (!StringUtils.hasText(departmentId)) {
            user.setDepartmentId(null);
            user.setDepartmentName(null);
            return;
        }
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new TicketValidationException("Invalid department"));
        user.setDepartmentId(department.getId());
        user.setDepartmentName(department.getDepartmentName());
    }

    private User requireUser(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new TicketAccessException("User not found"));
    }

    private User requireUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new TicketValidationException("Authenticated user could not be resolved"));
    }

    private UserSummaryResponse toSummary(User user) {
        return new UserSummaryResponse(
                user.getId(),
                user.getUsername(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole() == null ? null : user.getRole().name(),
                user.getDepartmentId(),
                user.getDepartmentName(),
                user.getLocation(),
                user.isActive(),
                user.getCreatedAt());
    }
}
