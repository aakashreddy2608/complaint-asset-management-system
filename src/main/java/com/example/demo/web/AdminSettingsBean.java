package com.example.demo.web;

import com.example.demo.dto.SystemConfigUpdateRequest;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.SystemConfig;
import com.example.demo.service.AdminConfigService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;

@Named
@RequestScoped
public class AdminSettingsBean {

    @Inject
    private AdminConfigService adminConfigService;

    private SystemConfigUpdateRequest draft = new SystemConfigUpdateRequest();

    @PostConstruct
    public void init() {
        SystemConfig config = adminConfigService.get();
        draft.setOrganizationName(config.getOrganizationName());
        draft.setDefaultTicketPrefix(config.getDefaultTicketPrefix());
        draft.setTimeZone(config.getTimeZone());
    }

    public void save() {
        try {
            String username = SecurityContextHolder.getContext().getAuthentication().getName();
            adminConfigService.update(draft, username);
            FacesContext.getCurrentInstance().addMessage(null,
                    new FacesMessage(FacesMessage.SEVERITY_INFO, "Saved", "System configuration updated."));
        } catch (TicketValidationException ex) {
            FacesContext.getCurrentInstance().addMessage(null,
                    new FacesMessage(FacesMessage.SEVERITY_ERROR, "Not saved", ex.getMessage()));
        }
    }

    public SystemConfigUpdateRequest getDraft() {
        return draft;
    }
}
