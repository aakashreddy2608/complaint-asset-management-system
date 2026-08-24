package com.example.demo.web;

import com.example.demo.dto.AssetRequest;
import com.example.demo.dto.PagedResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Asset;
import com.example.demo.model.AssetType;
import com.example.demo.model.Department;
import com.example.demo.model.Ticket;
import com.example.demo.model.enums.AssetStatus;
import com.example.demo.repository.AssetTypeRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.service.AdminAssetService;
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

// Loaded via @PostConstruct (not preRenderView): the assetTypes/departments lists back
// p:selectOneMenu dropdowns in the Save form, and JSF validates a submitted selection against
// its f:selectItems model during PROCESS_VALIDATIONS - if those lists are still empty at that
// point (as they would be if only populated via preRenderView, which runs later), a valid
// selection gets rejected as "not a valid option" before save() ever runs. Same root cause as
// AdminDepartmentsBean's per-row button issue, different symptom.
@Named
@RequestScoped
public class AdminAssetsBean {

    @Inject
    private AdminAssetService adminAssetService;

    @Inject
    private AssetTypeRepository assetTypeRepository;

    @Inject
    private DepartmentRepository departmentRepository;

    private PagedResponse<Asset> result;
    private List<AssetType> assetTypes;
    private List<Department> departments;
    private List<Ticket> ticketHistory;

    private String editId;
    private AssetRequest draft = new AssetRequest();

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
        assetTypes = assetTypeRepository.findByActiveTrue();
        departments = departmentRepository.findByActiveTrue();
        Pageable pageable = PageRequest.of(0, 50, Sort.by(Sort.Direction.ASC, "assetId"));
        result = adminAssetService.list(null, null, null, pageable);

        if (StringUtils.hasText(editId)) {
            Asset existing = adminAssetService.get(editId);
            draft.setAssetId(existing.getAssetId());
            draft.setAssetTypeId(existing.getAssetTypeId());
            draft.setSerialNumber(existing.getSerialNumber());
            draft.setModel(existing.getModel());
            draft.setManufacturer(existing.getManufacturer());
            draft.setDepartmentId(existing.getDepartmentId());
            draft.setLocation(existing.getLocation());
            draft.setCurrentStatus(existing.getCurrentStatus());
            ticketHistory = adminAssetService.getTicketHistory(editId);
        } else {
            ticketHistory = null;
        }
    }

    public void save() {
        resolveEditId();
        try {
            String username = currentUsername();
            if (StringUtils.hasText(editId)) {
                adminAssetService.update(editId, draft, username);
            } else {
                adminAssetService.create(draft, username);
            }
            editId = null;
            draft = new AssetRequest();
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void cancelEdit() {
        editId = null;
        draft = new AssetRequest();
    }

    private String currentUsername() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private void addError(String detail) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, "Action failed", detail));
    }

    public List<Asset> getAssets() {
        return result == null ? List.of() : result.getContent();
    }

    public List<AssetType> getAssetTypes() {
        return assetTypes;
    }

    public List<Department> getDepartments() {
        return departments;
    }

    public List<Ticket> getTicketHistory() {
        return ticketHistory;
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

    public AssetRequest getDraft() {
        return draft;
    }

    public AssetStatus[] getStatuses() {
        return AssetStatus.values();
    }
}
