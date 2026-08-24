package com.example.demo.model;

import com.example.demo.model.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "users")
public class User {

    @Id
    private String id;

    @Indexed(unique = true)
    @NotBlank
    private String username;

    // Never store a plaintext password field. Hashing is implemented in the security phase.
    @NotBlank
    private String passwordHash;

    @NotBlank
    private String name;

    @Indexed(unique = true)
    @NotBlank
    @Email
    private String email;

    private String phone;

    private String departmentId;
    private String departmentName;

    private Role role;

    private String location;

    private boolean active = true;

    // Test/demo-only escape hatch for a SUPERVISOR account that needs to exercise the Department
    // Coordinator workflow across every department at once (e.g. QA verifying the full college
    // rather than one department at a time), instead of the normal single-department scope.
    // Defaults to false for every account, including every existing one - SupervisorTicketService
    // only branches on this flag; a false value takes the exact same code path as before this
    // field existed, so no existing supervisor's authorization behavior changes.
    private boolean allDepartmentsAccess = false;

    private Instant createdAt;
    private Instant updatedAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isAllDepartmentsAccess() {
        return allDepartmentsAccess;
    }

    public void setAllDepartmentsAccess(boolean allDepartmentsAccess) {
        this.allDepartmentsAccess = allDepartmentsAccess;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
