package com.example.demo.security;

import com.example.demo.model.AssetType;
import com.example.demo.model.Category;
import com.example.demo.model.Department;
import com.example.demo.model.Location;
import com.example.demo.model.SlaRule;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.repository.AssetTypeRepository;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.LocationRepository;
import com.example.demo.repository.SlaRuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Instant;

// Active only under the "dev" profile. Ticket creation (Phase 4) needs at least one Department
// and Category to reference, and SLA calculation (Phase 6) needs an active SlaRule per priority;
// real Department/Category/SLA administration belongs to the Admin module in a later phase, so
// this only exists to make local testing possible. Ordered ahead of DevTestUserSeeder, which
// looks up department ids seeded here to assign supervisors/technicians to a department.
@Component
@Profile("dev")
@Order(1)
public class DevReferenceDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevReferenceDataSeeder.class);

    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;
    private final SlaRuleRepository slaRuleRepository;
    private final AssetTypeRepository assetTypeRepository;
    private final LocationRepository locationRepository;

    public DevReferenceDataSeeder(DepartmentRepository departmentRepository, CategoryRepository categoryRepository,
                                   SlaRuleRepository slaRuleRepository, AssetTypeRepository assetTypeRepository,
                                   LocationRepository locationRepository) {
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.slaRuleRepository = slaRuleRepository;
        this.assetTypeRepository = assetTypeRepository;
        this.locationRepository = locationRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        // College Complaint & Asset Management System - sample college departments. Admin can
        // add/deactivate its own departments (dynamic master data); these exist only so a fresh
        // dev database has something to raise a complaint against.
        seedDepartment("IT", "Computer Science and Engineering (CSE)");
        seedDepartment("HR", "Administration");
        seedDepartment("LEGAL", "Examination Cell");
        seedDepartment("SALES", "Library");
        seedDepartment("SECURITY", "Security");
        seedDepartment("ECE", "Electronics and Communication Engineering (ECE)");
        seedDepartment("EEE", "Electrical and Electronics Engineering (EEE)");
        seedDepartment("MECH", "Mechanical Engineering");
        seedDepartment("CIVIL", "Civil Engineering");

        seedCategory("HARDWARE", "Computer / Lab Equipment Problem");
        seedCategory("SOFTWARE", "Software Installation");
        seedCategory("NETWORK", "Internet / Wi-Fi Problem");
        seedCategory("EMAIL", "Email Problem");
        seedCategory("ACCOUNT_LOGIN", "Login / Password Problem");
        seedCategory("PRINTER", "Printer Problem");
        seedCategory("SYSTEM", "Classroom Equipment Problem");
        seedCategory("SECURITY", "Security");
        seedCategory("ACCESS_REQUEST", "Access Request");
        seedCategory("IT_SERVICE_REQUEST", "IT Service Request");
        seedCategory("PROJECTOR", "Projector Problem");
        seedCategory("SMARTBOARD", "Smart Board Problem");
        seedCategory("ELECTRICAL", "Electrical Problem");
        seedCategory("FAN_AC", "Fan / AC Problem");
        seedCategory("FURNITURE", "Furniture Problem");
        seedCategory("OTHER", "Other");

        // Response/resolution minutes per the example values in the Phase 6 spec.
        seedSlaRule(TicketPriority.CRITICAL, 15, 120);
        seedSlaRule(TicketPriority.HIGH, 30, 240);
        seedSlaRule(TicketPriority.MEDIUM, 120, 480);
        seedSlaRule(TicketPriority.LOW, 240, 1440);

        // Sample only - Admin can add/deactivate its own asset types (Phase 7 dynamic master data).
        seedAssetType("LAPTOP", "Laptop");
        seedAssetType("DESKTOP", "Desktop / Lab Computer");
        seedAssetType("PRINTER", "Printer");
        seedAssetType("MONITOR", "Monitor");
        seedAssetType("NETWORK_DEVICE", "Wi-Fi Router / Network Switch");
        seedAssetType("SERVER", "Server");
        seedAssetType("SMARTBOARD_DEV", "Smart Board");
        seedAssetType("CCTV", "CCTV Camera");
        seedAssetType("UPS", "UPS");
        seedAssetType("OTHER", "Other");

        // Sample only - Admin can add/deactivate its own locations.
        seedLocation("HQ", "Main Block");
        seedLocation("BR1", "Admin Block");
        seedLocation("DC1", "Computer Lab / Server Room");
        seedLocation("LIBRARY", "Library");
        seedLocation("SEMINAR", "Seminar Hall");
        seedLocation("CLASSROOM", "Classroom Block");
        seedLocation("HOSTEL", "Hostel Block");
    }

    private void seedDepartment(String code, String name) {
        if (departmentRepository.findByDepartmentCode(code).isPresent()) {
            return;
        }
        Department department = new Department();
        department.setDepartmentCode(code);
        department.setDepartmentName(name);
        department.setActive(true);
        Instant now = Instant.now();
        department.setCreatedAt(now);
        department.setUpdatedAt(now);
        departmentRepository.save(department);
        log.info("Seeded development department '{}'", code);
    }

    private void seedCategory(String code, String name) {
        if (categoryRepository.findByCode(code).isPresent()) {
            return;
        }
        Category category = new Category();
        category.setCode(code);
        category.setName(name);
        category.setActive(true);
        Instant now = Instant.now();
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        categoryRepository.save(category);
        log.info("Seeded development category '{}'", code);
    }

    private void seedAssetType(String code, String name) {
        if (assetTypeRepository.findByCode(code).isPresent()) {
            return;
        }
        AssetType assetType = new AssetType();
        assetType.setCode(code);
        assetType.setName(name);
        assetType.setActive(true);
        Instant now = Instant.now();
        assetType.setCreatedAt(now);
        assetType.setUpdatedAt(now);
        assetTypeRepository.save(assetType);
        log.info("Seeded development asset type '{}'", code);
    }

    private void seedLocation(String code, String name) {
        if (locationRepository.findByCode(code).isPresent()) {
            return;
        }
        Location location = new Location();
        location.setCode(code);
        location.setName(name);
        location.setActive(true);
        Instant now = Instant.now();
        location.setCreatedAt(now);
        location.setUpdatedAt(now);
        locationRepository.save(location);
        log.info("Seeded development location '{}'", code);
    }

    private void seedSlaRule(TicketPriority priority, int responseMinutes, int resolutionMinutes) {
        if (slaRuleRepository.findByPriority(priority).isPresent()) {
            return;
        }
        SlaRule rule = new SlaRule();
        rule.setPriority(priority);
        rule.setResponseTimeMinutes(responseMinutes);
        rule.setResolutionTimeMinutes(resolutionMinutes);
        rule.setActive(true);
        Instant now = Instant.now();
        rule.setCreatedAt(now);
        rule.setUpdatedAt(now);
        slaRuleRepository.save(rule);
        log.info("Seeded development SLA rule for priority {}", priority);
    }
}
