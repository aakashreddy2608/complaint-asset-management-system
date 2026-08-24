package com.example.demo.controller;

import com.example.demo.dto.SystemConfigUpdateRequest;
import com.example.demo.model.SystemConfig;
import com.example.demo.service.AdminConfigService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/config")
public class AdminConfigController {

    private final AdminConfigService adminConfigService;

    public AdminConfigController(AdminConfigService adminConfigService) {
        this.adminConfigService = adminConfigService;
    }

    @GetMapping
    public ResponseEntity<SystemConfig> get() {
        return ResponseEntity.ok(adminConfigService.get());
    }

    @PostMapping
    public ResponseEntity<SystemConfig> update(@Valid @RequestBody SystemConfigUpdateRequest request,
                                                Authentication authentication) {
        return ResponseEntity.ok(adminConfigService.update(request, authentication.getName()));
    }
}
