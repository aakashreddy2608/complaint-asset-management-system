package com.example.demo.web;

import com.example.demo.dto.AssetTypeRequest;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.AssetType;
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

// The mandatory "dynamic master data" proof point: creating an AssetType here (e.g. "Biometric
// Device") makes it available in the raise-ticket form's dropdown with no Java code change,
// since that dropdown reads AssetTypeRepository.findByActiveTrue() directly.
// See AdminDepartmentsBean for why this loads via @PostConstruct (not preRenderView) and
// resolves editId off the raw request-parameter map.
@Named
@RequestScoped
public class AdminAssetTypesBean {

    @Inject
    private AdminMasterDataService adminMasterDataService;

    private List<AssetType> assetTypes;
    private AssetTypeRequest draft = new AssetTypeRequest();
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
        assetTypes = adminMasterDataService.listAssetTypes();
        if (StringUtils.hasText(editId)) {
            assetTypes.stream().filter(a -> a.getId().equals(editId)).findFirst().ifPresent(a -> {
                draft.setCode(a.getCode());
                draft.setName(a.getName());
                draft.setDescription(a.getDescription());
            });
        }
    }

    public void save() {
        resolveEditId();
        try {
            String username = currentUsername();
            if (StringUtils.hasText(editId)) {
                adminMasterDataService.updateAssetType(editId, draft, username);
            } else {
                adminMasterDataService.createAssetType(draft, username);
            }
            draft = new AssetTypeRequest();
            editId = null;
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void toggleActive(String id) {
        try {
            adminMasterDataService.toggleAssetTypeActive(id, currentUsername());
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void cancelEdit() {
        draft = new AssetTypeRequest();
        editId = null;
    }

    private String currentUsername() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private void addError(String detail) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, "Action failed", detail));
    }

    public List<AssetType> getAssetTypes() {
        return assetTypes;
    }

    public AssetTypeRequest getDraft() {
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
