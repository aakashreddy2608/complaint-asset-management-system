package com.example.demo.web;

import com.example.demo.dto.DepartmentRequest;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Department;
import com.example.demo.service.AdminMasterDataService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.List;

// Loaded via @PostConstruct, NOT <f:event type="preRenderView"> - a p:dataTable's per-row
// command buttons (Edit/Deactivate) can only be decoded on postback if the table's backing list
// is already populated at APPLY_REQUEST_VALUES time, which is BEFORE preRenderView fires (that
// only runs right before RENDER_RESPONSE). @PostConstruct runs as soon as the bean is first
// touched, which is early enough. editId is likewise resolved directly off the raw
// request-parameter map rather than relying on <f:viewParam> binding timing, for the same
// underlying reason documented on TicketDetailsBean.
@Named
@RequestScoped
public class AdminDepartmentsBean {

    @Inject
    private AdminMasterDataService adminMasterDataService;

    private List<Department> departments;
    private DepartmentRequest draft = new DepartmentRequest();
    private String editId;

    @PostConstruct
    public void init() {
        resolveEditId();
        load();
    }

    private void resolveEditId() {
        if (!StringUtils.hasText(editId)) {
            FacesContext context = FacesContext.getCurrentInstance();
            if (context != null) {
                String raw = context.getExternalContext().getRequestParameterMap().get("editId");
                if (StringUtils.hasText(raw)) {
                    editId = raw;
                }
            }
        }
    }

    private void load() {
        departments = adminMasterDataService.listDepartments();
        if (StringUtils.hasText(editId)) {
            departments.stream().filter(d -> d.getId().equals(editId)).findFirst().ifPresent(d -> {
                draft.setDepartmentCode(d.getDepartmentCode());
                draft.setDepartmentName(d.getDepartmentName());
                draft.setDescription(d.getDescription());
            });
        }
    }

    public void save() {
        resolveEditId();
        try {
            String username = currentUsername();
            if (StringUtils.hasText(editId)) {
                adminMasterDataService.updateDepartment(editId, draft, username);
            } else {
                adminMasterDataService.createDepartment(draft, username);
            }
            draft = new DepartmentRequest();
            editId = null;
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void toggleActive(String id) {
        try {
            adminMasterDataService.toggleDepartmentActive(id, currentUsername());
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void cancelEdit() {
        draft = new DepartmentRequest();
        editId = null;
    }

    private String currentUsername() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private void addError(String detail) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, "Action failed", detail));
    }

    public List<Department> getDepartments() {
        return departments;
    }

    public DepartmentRequest getDraft() {
        return draft;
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
}
