package com.example.demo.service;

import com.example.demo.dto.AssetTypeRequest;
import com.example.demo.dto.CategoryRequest;
import com.example.demo.dto.DepartmentRequest;
import com.example.demo.dto.LocationRequest;
import com.example.demo.dto.SlaRuleUpdateRequest;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.AssetType;
import com.example.demo.model.Category;
import com.example.demo.model.Department;
import com.example.demo.model.Location;
import com.example.demo.model.SlaRule;
import com.example.demo.model.User;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.repository.AssetTypeRepository;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.LocationRepository;
import com.example.demo.repository.SlaRuleRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Company-configurable master data: Departments, Categories, Asset Types, Locations, and SLA
 * Rules. Kept as one cohesive service (rather than four near-identical CRUD services) since the
 * shape of "create/update/list/toggle-active" is the same for each; the field names genuinely
 * differ per entity so each still gets its own explicit methods rather than a generic/reflective
 * abstraction. None of these ever hardcode organization-specific values - every value shown to a
 * user comes from these MongoDB collections.
 */
@Service
public class AdminMasterDataService {

    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;
    private final AssetTypeRepository assetTypeRepository;
    private final LocationRepository locationRepository;
    private final SlaRuleRepository slaRuleRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public AdminMasterDataService(DepartmentRepository departmentRepository, CategoryRepository categoryRepository,
                                   AssetTypeRepository assetTypeRepository, LocationRepository locationRepository,
                                   SlaRuleRepository slaRuleRepository, UserRepository userRepository,
                                   AuditLogService auditLogService) {
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.assetTypeRepository = assetTypeRepository;
        this.locationRepository = locationRepository;
        this.slaRuleRepository = slaRuleRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    // ---------------------------------------------------------------- Departments

    public List<Department> listDepartments() {
        return departmentRepository.findAll();
    }

    public Department createDepartment(DepartmentRequest request, String performedByUsername) {
        if (departmentRepository.findByDepartmentCode(request.getDepartmentCode()).isPresent()) {
            throw new TicketValidationException("Department code already exists");
        }
        Department department = new Department();
        department.setDepartmentCode(request.getDepartmentCode().trim());
        department.setDepartmentName(request.getDepartmentName().trim());
        department.setDescription(request.getDescription());
        department.setActive(true);
        Instant now = Instant.now();
        department.setCreatedAt(now);
        department.setUpdatedAt(now);
        Department saved = departmentRepository.save(department);
        audit("DEPARTMENT_CREATED", "DEPARTMENT", saved.getId(), null, saved.getDepartmentName(), performedByUsername);
        return saved;
    }

    public Department updateDepartment(String id, DepartmentRequest request, String performedByUsername) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new TicketAccessException("Department not found"));
        departmentRepository.findByDepartmentCode(request.getDepartmentCode()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new TicketValidationException("Department code already exists");
            }
        });
        department.setDepartmentCode(request.getDepartmentCode().trim());
        department.setDepartmentName(request.getDepartmentName().trim());
        department.setDescription(request.getDescription());
        department.setUpdatedAt(Instant.now());
        Department saved = departmentRepository.save(department);
        audit("DEPARTMENT_UPDATED", "DEPARTMENT", saved.getId(), null, saved.getDepartmentName(), performedByUsername);
        return saved;
    }

    public Department toggleDepartmentActive(String id, String performedByUsername) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new TicketAccessException("Department not found"));
        department.setActive(!department.isActive());
        department.setUpdatedAt(Instant.now());
        Department saved = departmentRepository.save(department);
        audit(saved.isActive() ? "DEPARTMENT_ACTIVATED" : "DEPARTMENT_DEACTIVATED", "DEPARTMENT", saved.getId(),
                null, String.valueOf(saved.isActive()), performedByUsername);
        return saved;
    }

    // ---------------------------------------------------------------- Categories

    public List<Category> listCategories() {
        return categoryRepository.findAll();
    }

    public Category createCategory(CategoryRequest request, String performedByUsername) {
        if (categoryRepository.findByCode(request.getCode()).isPresent()) {
            throw new TicketValidationException("Category code already exists");
        }
        Category category = new Category();
        category.setCode(request.getCode().trim());
        category.setName(request.getName().trim());
        category.setDescription(request.getDescription());
        category.setActive(true);
        Instant now = Instant.now();
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        Category saved = categoryRepository.save(category);
        audit("CATEGORY_CREATED", "CATEGORY", saved.getId(), null, saved.getName(), performedByUsername);
        return saved;
    }

    public Category updateCategory(String id, CategoryRequest request, String performedByUsername) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new TicketAccessException("Category not found"));
        categoryRepository.findByCode(request.getCode()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new TicketValidationException("Category code already exists");
            }
        });
        category.setCode(request.getCode().trim());
        category.setName(request.getName().trim());
        category.setDescription(request.getDescription());
        category.setUpdatedAt(Instant.now());
        Category saved = categoryRepository.save(category);
        audit("CATEGORY_UPDATED", "CATEGORY", saved.getId(), null, saved.getName(), performedByUsername);
        return saved;
    }

    public Category toggleCategoryActive(String id, String performedByUsername) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new TicketAccessException("Category not found"));
        category.setActive(!category.isActive());
        category.setUpdatedAt(Instant.now());
        Category saved = categoryRepository.save(category);
        audit(saved.isActive() ? "CATEGORY_ACTIVATED" : "CATEGORY_DEACTIVATED", "CATEGORY", saved.getId(),
                null, String.valueOf(saved.isActive()), performedByUsername);
        return saved;
    }

    // ---------------------------------------------------------------- Asset Types

    public List<AssetType> listAssetTypes() {
        return assetTypeRepository.findAll();
    }

    public AssetType createAssetType(AssetTypeRequest request, String performedByUsername) {
        if (assetTypeRepository.findByCode(request.getCode()).isPresent()) {
            throw new TicketValidationException("Asset type code already exists");
        }
        AssetType assetType = new AssetType();
        assetType.setCode(request.getCode().trim());
        assetType.setName(request.getName().trim());
        assetType.setDescription(request.getDescription());
        assetType.setActive(true);
        Instant now = Instant.now();
        assetType.setCreatedAt(now);
        assetType.setUpdatedAt(now);
        AssetType saved = assetTypeRepository.save(assetType);
        audit("ASSET_TYPE_CREATED", "ASSET_TYPE", saved.getId(), null, saved.getName(), performedByUsername);
        return saved;
    }

    public AssetType updateAssetType(String id, AssetTypeRequest request, String performedByUsername) {
        AssetType assetType = assetTypeRepository.findById(id)
                .orElseThrow(() -> new TicketAccessException("Asset type not found"));
        assetTypeRepository.findByCode(request.getCode()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new TicketValidationException("Asset type code already exists");
            }
        });
        assetType.setCode(request.getCode().trim());
        assetType.setName(request.getName().trim());
        assetType.setDescription(request.getDescription());
        assetType.setUpdatedAt(Instant.now());
        AssetType saved = assetTypeRepository.save(assetType);
        audit("ASSET_TYPE_UPDATED", "ASSET_TYPE", saved.getId(), null, saved.getName(), performedByUsername);
        return saved;
    }

    public AssetType toggleAssetTypeActive(String id, String performedByUsername) {
        AssetType assetType = assetTypeRepository.findById(id)
                .orElseThrow(() -> new TicketAccessException("Asset type not found"));
        assetType.setActive(!assetType.isActive());
        assetType.setUpdatedAt(Instant.now());
        AssetType saved = assetTypeRepository.save(assetType);
        audit(saved.isActive() ? "ASSET_TYPE_ACTIVATED" : "ASSET_TYPE_DEACTIVATED", "ASSET_TYPE", saved.getId(),
                null, String.valueOf(saved.isActive()), performedByUsername);
        return saved;
    }

    // ---------------------------------------------------------------- Locations

    public List<Location> listLocations() {
        return locationRepository.findAll();
    }

    public Location createLocation(LocationRequest request, String performedByUsername) {
        if (locationRepository.findByCode(request.getCode()).isPresent()) {
            throw new TicketValidationException("Location code already exists");
        }
        Location location = new Location();
        location.setCode(request.getCode().trim());
        location.setName(request.getName().trim());
        location.setAddress(request.getAddress());
        location.setActive(true);
        Instant now = Instant.now();
        location.setCreatedAt(now);
        location.setUpdatedAt(now);
        Location saved = locationRepository.save(location);
        audit("LOCATION_CREATED", "LOCATION", saved.getId(), null, saved.getName(), performedByUsername);
        return saved;
    }

    public Location updateLocation(String id, LocationRequest request, String performedByUsername) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new TicketAccessException("Location not found"));
        locationRepository.findByCode(request.getCode()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new TicketValidationException("Location code already exists");
            }
        });
        location.setCode(request.getCode().trim());
        location.setName(request.getName().trim());
        location.setAddress(request.getAddress());
        location.setUpdatedAt(Instant.now());
        Location saved = locationRepository.save(location);
        audit("LOCATION_UPDATED", "LOCATION", saved.getId(), null, saved.getName(), performedByUsername);
        return saved;
    }

    public Location toggleLocationActive(String id, String performedByUsername) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new TicketAccessException("Location not found"));
        location.setActive(!location.isActive());
        location.setUpdatedAt(Instant.now());
        Location saved = locationRepository.save(location);
        audit(saved.isActive() ? "LOCATION_ACTIVATED" : "LOCATION_DEACTIVATED", "LOCATION", saved.getId(),
                null, String.valueOf(saved.isActive()), performedByUsername);
        return saved;
    }

    // ---------------------------------------------------------------- SLA Rules

    // Always exactly one document per TicketPriority (unique-indexed) - "management" here means
    // editing the 4 existing rules, not creating arbitrary new ones, since the architecture does
    // not support multiple concurrent active rules per priority (see Ticket model comment).
    public List<SlaRule> listSlaRules() {
        return slaRuleRepository.findAll().stream()
                .sorted((a, b) -> a.getPriority().compareTo(b.getPriority()))
                .collect(Collectors.toList());
    }

    public SlaRule updateSlaRule(TicketPriority priority, SlaRuleUpdateRequest request, String performedByUsername) {
        if (request.getResponseTimeMinutes() == null || request.getResponseTimeMinutes() <= 0
                || request.getResolutionTimeMinutes() == null || request.getResolutionTimeMinutes() <= 0) {
            throw new TicketValidationException("Response and resolution time must be greater than zero");
        }
        if (request.getResponseTimeMinutes() >= request.getResolutionTimeMinutes()) {
            throw new TicketValidationException("Response time must be less than resolution time");
        }

        SlaRule rule = slaRuleRepository.findByPriority(priority).orElseGet(() -> {
            SlaRule fresh = new SlaRule();
            fresh.setPriority(priority);
            fresh.setCreatedAt(Instant.now());
            return fresh;
        });

        String previous = rule.getResponseTimeMinutes() + "/" + rule.getResolutionTimeMinutes() + "min, active="
                + rule.isActive();

        rule.setResponseTimeMinutes(request.getResponseTimeMinutes());
        rule.setResolutionTimeMinutes(request.getResolutionTimeMinutes());
        rule.setActive(request.isActive());
        rule.setUpdatedAt(Instant.now());

        SlaRule saved = slaRuleRepository.save(rule);
        audit("SLA_RULE_UPDATED", "SLA_RULE", saved.getId(), previous,
                saved.getResponseTimeMinutes() + "/" + saved.getResolutionTimeMinutes() + "min, active=" + saved.isActive(),
                performedByUsername);
        return saved;
    }

    // ---------------------------------------------------------------- helpers

    private void audit(String action, String entityType, String entityId, String previousValue, String newValue,
                        String performedByUsername) {
        User performer = userRepository.findByUsername(performedByUsername)
                .orElseThrow(() -> new TicketValidationException("Authenticated user could not be resolved"));
        auditLogService.record(action, entityType, entityId, previousValue, newValue, null, performer);
    }
}
