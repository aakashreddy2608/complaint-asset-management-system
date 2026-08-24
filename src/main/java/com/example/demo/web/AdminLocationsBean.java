package com.example.demo.web;

import com.example.demo.dto.LocationRequest;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Location;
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

// See AdminDepartmentsBean for why this loads via @PostConstruct (not preRenderView) and
// resolves editId off the raw request-parameter map.
@Named
@RequestScoped
public class AdminLocationsBean {

    @Inject
    private AdminMasterDataService adminMasterDataService;

    private List<Location> locations;
    private LocationRequest draft = new LocationRequest();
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
        locations = adminMasterDataService.listLocations();
        if (StringUtils.hasText(editId)) {
            locations.stream().filter(l -> l.getId().equals(editId)).findFirst().ifPresent(l -> {
                draft.setCode(l.getCode());
                draft.setName(l.getName());
                draft.setAddress(l.getAddress());
            });
        }
    }

    public void save() {
        resolveEditId();
        try {
            String username = currentUsername();
            if (StringUtils.hasText(editId)) {
                adminMasterDataService.updateLocation(editId, draft, username);
            } else {
                adminMasterDataService.createLocation(draft, username);
            }
            draft = new LocationRequest();
            editId = null;
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void toggleActive(String id) {
        try {
            adminMasterDataService.toggleLocationActive(id, currentUsername());
            load();
        } catch (TicketAccessException | TicketValidationException ex) {
            addError(ex.getMessage());
        }
    }

    public void cancelEdit() {
        draft = new LocationRequest();
        editId = null;
    }

    private String currentUsername() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private void addError(String detail) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, "Action failed", detail));
    }

    public List<Location> getLocations() {
        return locations;
    }

    public LocationRequest getDraft() {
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
