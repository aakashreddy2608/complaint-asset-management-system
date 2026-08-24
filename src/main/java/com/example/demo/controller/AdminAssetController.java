package com.example.demo.controller;

import com.example.demo.dto.AssetRequest;
import com.example.demo.dto.PagedResponse;
import com.example.demo.model.Asset;
import com.example.demo.model.Ticket;
import com.example.demo.model.enums.AssetStatus;
import com.example.demo.service.AdminAssetService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/assets")
public class AdminAssetController {

    private final AdminAssetService adminAssetService;

    public AdminAssetController(AdminAssetService adminAssetService) {
        this.adminAssetService = adminAssetService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<Asset>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) AssetStatus status,
            @RequestParam(required = false) String search) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), size, Sort.by(Sort.Direction.ASC, "assetId"));
        return ResponseEntity.ok(adminAssetService.list(departmentId, status, search, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Asset> get(@PathVariable String id) {
        return ResponseEntity.ok(adminAssetService.get(id));
    }

    @GetMapping("/{id}/tickets")
    public ResponseEntity<List<Ticket>> ticketHistory(@PathVariable String id) {
        return ResponseEntity.ok(adminAssetService.getTicketHistory(id));
    }

    @PostMapping
    public ResponseEntity<Asset> create(@Valid @RequestBody AssetRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminAssetService.create(request, authentication.getName()));
    }

    @PostMapping("/{id}/update")
    public ResponseEntity<Asset> update(@PathVariable String id, @Valid @RequestBody AssetRequest request,
                                         Authentication authentication) {
        return ResponseEntity.ok(adminAssetService.update(id, request, authentication.getName()));
    }

    @PostMapping("/{id}/status")
    public ResponseEntity<Asset> changeStatus(@PathVariable String id, @RequestBody Map<String, String> body,
                                               Authentication authentication) {
        AssetStatus status = AssetStatus.valueOf(body.get("status"));
        return ResponseEntity.ok(adminAssetService.changeStatus(id, status, authentication.getName()));
    }
}
