package com.example.demo.controller;

import com.example.demo.dto.AssetTypeRequest;
import com.example.demo.dto.CategoryRequest;
import com.example.demo.dto.DepartmentRequest;
import com.example.demo.dto.LocationRequest;
import com.example.demo.dto.SlaRuleUpdateRequest;
import com.example.demo.model.AssetType;
import com.example.demo.model.Category;
import com.example.demo.model.Department;
import com.example.demo.model.Location;
import com.example.demo.model.SlaRule;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.service.AdminMasterDataService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// URL-level access is restricted to ROLE_ADMIN in SecurityConfig (/api/admin/**). Master data
// (departments/categories/asset types/locations/SLA rules) is small and read entirely - no
// pagination is needed for these bounded reference lists (see AdminMasterDataService).
@RestController
@RequestMapping("/api/admin")
public class AdminMasterDataController {

    private final AdminMasterDataService adminMasterDataService;

    public AdminMasterDataController(AdminMasterDataService adminMasterDataService) {
        this.adminMasterDataService = adminMasterDataService;
    }

    // ---- Departments ----

    @GetMapping("/departments")
    public ResponseEntity<List<Department>> listDepartments() {
        return ResponseEntity.ok(adminMasterDataService.listDepartments());
    }

    @PostMapping("/departments")
    public ResponseEntity<Department> createDepartment(@Valid @RequestBody DepartmentRequest request,
                                                         Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminMasterDataService.createDepartment(request, authentication.getName()));
    }

    @PostMapping("/departments/{id}/update")
    public ResponseEntity<Department> updateDepartment(@PathVariable String id,
                                                         @Valid @RequestBody DepartmentRequest request,
                                                         Authentication authentication) {
        return ResponseEntity.ok(adminMasterDataService.updateDepartment(id, request, authentication.getName()));
    }

    @PostMapping("/departments/{id}/toggle-active")
    public ResponseEntity<Department> toggleDepartment(@PathVariable String id, Authentication authentication) {
        return ResponseEntity.ok(adminMasterDataService.toggleDepartmentActive(id, authentication.getName()));
    }

    // ---- Categories ----

    @GetMapping("/categories")
    public ResponseEntity<List<Category>> listCategories() {
        return ResponseEntity.ok(adminMasterDataService.listCategories());
    }

    @PostMapping("/categories")
    public ResponseEntity<Category> createCategory(@Valid @RequestBody CategoryRequest request,
                                                     Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminMasterDataService.createCategory(request, authentication.getName()));
    }

    @PostMapping("/categories/{id}/update")
    public ResponseEntity<Category> updateCategory(@PathVariable String id, @Valid @RequestBody CategoryRequest request,
                                                     Authentication authentication) {
        return ResponseEntity.ok(adminMasterDataService.updateCategory(id, request, authentication.getName()));
    }

    @PostMapping("/categories/{id}/toggle-active")
    public ResponseEntity<Category> toggleCategory(@PathVariable String id, Authentication authentication) {
        return ResponseEntity.ok(adminMasterDataService.toggleCategoryActive(id, authentication.getName()));
    }

    // ---- Asset Types ----

    @GetMapping("/asset-types")
    public ResponseEntity<List<AssetType>> listAssetTypes() {
        return ResponseEntity.ok(adminMasterDataService.listAssetTypes());
    }

    @PostMapping("/asset-types")
    public ResponseEntity<AssetType> createAssetType(@Valid @RequestBody AssetTypeRequest request,
                                                       Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminMasterDataService.createAssetType(request, authentication.getName()));
    }

    @PostMapping("/asset-types/{id}/update")
    public ResponseEntity<AssetType> updateAssetType(@PathVariable String id, @Valid @RequestBody AssetTypeRequest request,
                                                       Authentication authentication) {
        return ResponseEntity.ok(adminMasterDataService.updateAssetType(id, request, authentication.getName()));
    }

    @PostMapping("/asset-types/{id}/toggle-active")
    public ResponseEntity<AssetType> toggleAssetType(@PathVariable String id, Authentication authentication) {
        return ResponseEntity.ok(adminMasterDataService.toggleAssetTypeActive(id, authentication.getName()));
    }

    // ---- Locations ----

    @GetMapping("/locations")
    public ResponseEntity<List<Location>> listLocations() {
        return ResponseEntity.ok(adminMasterDataService.listLocations());
    }

    @PostMapping("/locations")
    public ResponseEntity<Location> createLocation(@Valid @RequestBody LocationRequest request,
                                                     Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminMasterDataService.createLocation(request, authentication.getName()));
    }

    @PostMapping("/locations/{id}/update")
    public ResponseEntity<Location> updateLocation(@PathVariable String id, @Valid @RequestBody LocationRequest request,
                                                     Authentication authentication) {
        return ResponseEntity.ok(adminMasterDataService.updateLocation(id, request, authentication.getName()));
    }

    @PostMapping("/locations/{id}/toggle-active")
    public ResponseEntity<Location> toggleLocation(@PathVariable String id, Authentication authentication) {
        return ResponseEntity.ok(adminMasterDataService.toggleLocationActive(id, authentication.getName()));
    }

    // ---- SLA Rules ----

    @GetMapping("/sla-rules")
    public ResponseEntity<List<SlaRule>> listSlaRules() {
        return ResponseEntity.ok(adminMasterDataService.listSlaRules());
    }

    @PostMapping("/sla-rules/{priority}")
    public ResponseEntity<SlaRule> updateSlaRule(@PathVariable TicketPriority priority,
                                                  @Valid @RequestBody SlaRuleUpdateRequest request,
                                                  Authentication authentication) {
        return ResponseEntity.ok(adminMasterDataService.updateSlaRule(priority, request, authentication.getName()));
    }
}
