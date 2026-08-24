package com.example.demo.web;

import com.example.demo.dto.CreateUserRequest;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.ResetPasswordRequest;
import com.example.demo.dto.UpdateUserRequest;
import com.example.demo.dto.UserSummaryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Department;
import com.example.demo.model.enums.Role;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.service.AdminUserService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;

// Loaded via @PostConstruct (not preRenderView) and all URL-driven state (editId, roleFilter)
// is resolved directly off the raw request-parameter map - see AdminDepartmentsBean for why: a
// p:dataTable's per-row command buttons (Edit/Toggle) can only be decoded on postback if the
// table's backing list is already populated at APPLY_REQUEST_VALUES time, which is before
// preRenderView (or <f:viewParam> binding) ever runs.
@Named
@RequestScoped
public class AdminUsersBean {

    @Inject
    private AdminUserService adminUserService;

    @Inject
    private DepartmentRepository departmentRepository;

    private String roleFilter = "";
    private String search;
    private PagedResponse<UserSummaryResponse> result;
    private List<Department> departments;

    private String editId;
    private CreateUserRequest createDraft = new CreateUserRequest();
    private UpdateUserRequest updateDraft = new UpdateUserRequest();
    private String newPassword;

    @PostConstruct
    public void init() {
        resolveEditId();
        resolveRawParam("roleFilter", v -> roleFilter = v);
        load();
    }

    private void resolveEditId() {
        resolveRawParam("editId", v -> editId = v);
    }

    private void resolveRawParam(String name, java.util.function.Consumer<String> setter) {
        FacesContext context = FacesContext.getCurrentInstance();
        if (context != null) {
            String raw = context.getExternalContext().getRequestParameterMap().get(name);
            if (StringUtils.hasText(raw)) {
                setter.accept(raw);
            }
        }
    }

    private void load() {
        departments = departmentRepository.findByActiveTrue();
        Role role = StringUtils.hasText(roleFilter) ? Role.valueOf(roleFilter) : null;
        Pageable pageable = PageRequest.of(0, 50, Sort.by(Sort.Direction.ASC, "username"));
        result = adminUserService.list(role, search, pageable);

        if (StringUtils.hasText(editId)) {
            UserSummaryResponse existing = adminUserService.get(editId);
            updateDraft.setName(existing.getName());
            updateDraft.setEmail(existing.getEmail());
            updateDraft.setPhone(existing.getPhone());
            updateDraft.setRole(Role.valueOf(existing.getRole()));
            updateDraft.setDepartmentId(existing.getDepartmentId());
            updateDraft.setLocation(existing.getLocation());
            updateDraft.setActive(existing.isActive());
        }
    }

    public void createUser() {
        try {
            adminUserService.create(createDraft, currentUsername());
            createDraft = new CreateUserRequest();
            load();
        } catch (TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void updateUser() {
        resolveEditId();
        if (!StringUtils.hasText(editId)) {
            addError("No user selected to update. Click Edit on a user row first.");
            return;
        }
        try {
            adminUserService.update(editId, updateDraft, currentUsername());
            editId = null;
            updateDraft = new UpdateUserRequest();
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void toggleActive(String id) {
        try {
            adminUserService.toggleActive(id, currentUsername());
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void resetPassword() {
        resolveEditId();
        if (!StringUtils.hasText(editId)) {
            addError("Select a user to edit first, then reset their password.");
            return;
        }
        if (!StringUtils.hasText(newPassword) || newPassword.length() < 8) {
            addError("New password must be at least 8 characters.");
            return;
        }
        try {
            ResetPasswordRequest request = new ResetPasswordRequest();
            request.setNewPassword(newPassword);
            adminUserService.resetPassword(editId, request, currentUsername());
            newPassword = null;
            FacesContext.getCurrentInstance().addMessage(null,
                    new FacesMessage(FacesMessage.SEVERITY_INFO, "Password reset", "The user's password has been reset."));
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void cancelEdit() {
        editId = null;
        updateDraft = new UpdateUserRequest();
        newPassword = null;
    }

    private String currentUsername() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private void addError(String detail) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, "Action failed", detail));
    }

    public List<UserSummaryResponse> getUsers() {
        return result == null ? List.of() : result.getContent();
    }

    public List<Department> getDepartments() {
        return departments;
    }

    public String getRoleFilter() {
        return roleFilter;
    }

    public void setRoleFilter(String roleFilter) {
        this.roleFilter = roleFilter;
    }

    public String getSearch() {
        return search;
    }

    public void setSearch(String search) {
        this.search = search;
    }

    public String getEditId() {
        return editId;
    }

    public void setEditId(String editId) {
        this.editId = editId;
    }

    public boolean isEditing() {
        return StringUtils.hasText(editId);
    }

    public CreateUserRequest getCreateDraft() {
        return createDraft;
    }

    public UpdateUserRequest getUpdateDraft() {
        return updateDraft;
    }

    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }

    public Role[] getRoles() {
        return Role.values();
    }
}
