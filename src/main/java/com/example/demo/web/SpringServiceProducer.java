package com.example.demo.web;

import com.example.demo.repository.AssetRepository;
import com.example.demo.repository.AssetTypeRepository;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.LocationRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.AdminAssetService;
import com.example.demo.service.AdminConfigService;
import com.example.demo.service.AdminDashboardService;
import com.example.demo.service.AdminMasterDataService;
import com.example.demo.service.AdminTicketService;
import com.example.demo.service.AdminUserService;
import com.example.demo.service.AnalyticsService;
import com.example.demo.service.AuditLogService;
import com.example.demo.service.NotificationService;
import com.example.demo.service.SupervisorTicketService;
import com.example.demo.service.TechnicianTicketService;
import com.example.demo.service.TicketService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

// Bridges Spring-managed beans into CDI so JSF-managed (@Named) beans can @Inject them. Spring
// Data MongoDB advertises its own CDI extension for repositories at startup, but it does not
// reliably satisfy @Inject points under this project's bean-discovery-mode="annotated" Weld
// setup (verified: @Inject CategoryRepository failed deployment validation) - so every Spring
// type consumed by a CDI bean is produced explicitly here instead of relying on it.
@ApplicationScoped
public class SpringServiceProducer {

    @Produces
    public TicketService ticketService() {
        return SpringContextHolder.getApplicationContext().getBean(TicketService.class);
    }

    @Produces
    public DepartmentRepository departmentRepository() {
        return SpringContextHolder.getApplicationContext().getBean(DepartmentRepository.class);
    }

    @Produces
    public CategoryRepository categoryRepository() {
        return SpringContextHolder.getApplicationContext().getBean(CategoryRepository.class);
    }

    @Produces
    public AssetTypeRepository assetTypeRepository() {
        return SpringContextHolder.getApplicationContext().getBean(AssetTypeRepository.class);
    }

    @Produces
    public AssetRepository assetRepository() {
        return SpringContextHolder.getApplicationContext().getBean(AssetRepository.class);
    }

    @Produces
    public LocationRepository locationRepository() {
        return SpringContextHolder.getApplicationContext().getBean(LocationRepository.class);
    }

    @Produces
    public UserRepository userRepository() {
        return SpringContextHolder.getApplicationContext().getBean(UserRepository.class);
    }

    @Produces
    public SupervisorTicketService supervisorTicketService() {
        return SpringContextHolder.getApplicationContext().getBean(SupervisorTicketService.class);
    }

    @Produces
    public TechnicianTicketService technicianTicketService() {
        return SpringContextHolder.getApplicationContext().getBean(TechnicianTicketService.class);
    }

    @Produces
    public AdminUserService adminUserService() {
        return SpringContextHolder.getApplicationContext().getBean(AdminUserService.class);
    }

    @Produces
    public AdminMasterDataService adminMasterDataService() {
        return SpringContextHolder.getApplicationContext().getBean(AdminMasterDataService.class);
    }

    @Produces
    public AdminAssetService adminAssetService() {
        return SpringContextHolder.getApplicationContext().getBean(AdminAssetService.class);
    }

    @Produces
    public AdminTicketService adminTicketService() {
        return SpringContextHolder.getApplicationContext().getBean(AdminTicketService.class);
    }

    @Produces
    public AdminDashboardService adminDashboardService() {
        return SpringContextHolder.getApplicationContext().getBean(AdminDashboardService.class);
    }

    @Produces
    public AuditLogService auditLogService() {
        return SpringContextHolder.getApplicationContext().getBean(AuditLogService.class);
    }

    @Produces
    public AdminConfigService adminConfigService() {
        return SpringContextHolder.getApplicationContext().getBean(AdminConfigService.class);
    }

    @Produces
    public NotificationService notificationService() {
        return SpringContextHolder.getApplicationContext().getBean(NotificationService.class);
    }

    @Produces
    public AnalyticsService analyticsService() {
        return SpringContextHolder.getApplicationContext().getBean(AnalyticsService.class);
    }
}
