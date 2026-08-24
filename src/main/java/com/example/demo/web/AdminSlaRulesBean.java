package com.example.demo.web;

import com.example.demo.dto.SlaRuleUpdateRequest;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.SlaRule;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.service.AdminMasterDataService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;

@Named
@RequestScoped
public class AdminSlaRulesBean {

    @Inject
    private AdminMasterDataService adminMasterDataService;

    private List<Row> rows;

    @PostConstruct
    public void init() {
        load();
    }

    private void load() {
        rows = new ArrayList<>();
        for (SlaRule rule : adminMasterDataService.listSlaRules()) {
            rows.add(new Row(rule));
        }
    }

    public void saveAll() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            for (Row row : rows) {
                SlaRuleUpdateRequest request = new SlaRuleUpdateRequest();
                request.setResponseTimeMinutes(row.getResponseTimeMinutes());
                request.setResolutionTimeMinutes(row.getResolutionTimeMinutes());
                request.setActive(row.isActive());
                adminMasterDataService.updateSlaRule(row.getPriority(), request, username);
            }
            load();
            FacesContext.getCurrentInstance().addMessage(null,
                    new FacesMessage(FacesMessage.SEVERITY_INFO, "Saved", "SLA rules updated."));
        } catch (TicketValidationException ex) {
            FacesContext.getCurrentInstance().addMessage(null,
                    new FacesMessage(FacesMessage.SEVERITY_ERROR, "Not saved", ex.getMessage()));
        }
    }

    public List<Row> getRows() {
        return rows;
    }

    public static class Row {
        private final TicketPriority priority;
        private Integer responseTimeMinutes;
        private Integer resolutionTimeMinutes;
        private boolean active;

        public Row(SlaRule rule) {
            this.priority = rule.getPriority();
            this.responseTimeMinutes = rule.getResponseTimeMinutes();
            this.resolutionTimeMinutes = rule.getResolutionTimeMinutes();
            this.active = rule.isActive();
        }

        public TicketPriority getPriority() {
            return priority;
        }

        public Integer getResponseTimeMinutes() {
            return responseTimeMinutes;
        }

        public void setResponseTimeMinutes(Integer responseTimeMinutes) {
            this.responseTimeMinutes = responseTimeMinutes;
        }

        public Integer getResolutionTimeMinutes() {
            return resolutionTimeMinutes;
        }

        public void setResolutionTimeMinutes(Integer resolutionTimeMinutes) {
            this.resolutionTimeMinutes = resolutionTimeMinutes;
        }

        public boolean isActive() {
            return active;
        }

        public void setActive(boolean active) {
            this.active = active;
        }
    }
}
