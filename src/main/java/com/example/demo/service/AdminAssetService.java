package com.example.demo.service;

import com.example.demo.dto.AssetRequest;
import com.example.demo.dto.PagedResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Asset;
import com.example.demo.model.AssetType;
import com.example.demo.model.Department;
import com.example.demo.model.Ticket;
import com.example.demo.model.User;
import com.example.demo.model.enums.AssetStatus;
import com.example.demo.repository.AssetRepository;
import com.example.demo.repository.AssetTypeRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.TicketRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;

@Service
public class AdminAssetService {

    private final AssetRepository assetRepository;
    private final AssetTypeRepository assetTypeRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final TicketRepository ticketRepository;
    private final MongoTemplate mongoTemplate;
    private final AuditLogService auditLogService;

    public AdminAssetService(AssetRepository assetRepository, AssetTypeRepository assetTypeRepository,
                              DepartmentRepository departmentRepository, UserRepository userRepository,
                              TicketRepository ticketRepository, MongoTemplate mongoTemplate,
                              AuditLogService auditLogService) {
        this.assetRepository = assetRepository;
        this.assetTypeRepository = assetTypeRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.ticketRepository = ticketRepository;
        this.mongoTemplate = mongoTemplate;
        this.auditLogService = auditLogService;
    }

    public PagedResponse<Asset> list(String departmentId, AssetStatus status, String search, Pageable pageable) {
        List<Criteria> clauses = new java.util.ArrayList<>();
        if (StringUtils.hasText(departmentId)) {
            clauses.add(Criteria.where("departmentId").is(departmentId));
        }
        if (status != null) {
            clauses.add(Criteria.where("currentStatus").is(status));
        }
        if (StringUtils.hasText(search)) {
            String pattern = java.util.regex.Pattern.quote(search.trim());
            clauses.add(new Criteria().orOperator(
                    Criteria.where("assetId").regex(pattern, "i"),
                    Criteria.where("serialNumber").regex(pattern, "i")));
        }

        Query countQuery = new Query();
        if (!clauses.isEmpty()) {
            countQuery.addCriteria(new Criteria().andOperator(clauses.toArray(new Criteria[0])));
        }
        long total = mongoTemplate.count(countQuery, Asset.class);

        Query pageQuery = Query.of(countQuery).with(pageable);
        List<Asset> assets = mongoTemplate.find(pageQuery, Asset.class);

        int totalPages = pageable.getPageSize() == 0 ? 1 : (int) Math.ceil((double) total / pageable.getPageSize());
        return new PagedResponse<>(assets, pageable.getPageNumber(), pageable.getPageSize(), total, totalPages);
    }

    public Asset get(String id) {
        return assetRepository.findById(id).orElseThrow(() -> new TicketAccessException("Asset not found"));
    }

    // Bounded to one asset's own ticket history - not the organization's whole ticket collection.
    public List<Ticket> getTicketHistory(String assetId) {
        Asset asset = get(assetId);
        return ticketRepository.findByAssetId(asset.getAssetId());
    }

    public Asset create(AssetRequest request, String performedByUsername) {
        if (assetRepository.findByAssetId(request.getAssetId()).isPresent()) {
            throw new TicketValidationException("Asset ID already exists");
        }
        Asset asset = new Asset();
        asset.setAssetId(request.getAssetId().trim());
        applyRequestFields(asset, request);
        asset.setCreatedAt(Instant.now());
        asset.setUpdatedAt(Instant.now());
        Asset saved = assetRepository.save(asset);
        audit("ASSET_CREATED", saved.getId(), null, saved.getAssetId(), performedByUsername);
        return saved;
    }

    public Asset update(String id, AssetRequest request, String performedByUsername) {
        Asset asset = get(id);
        assetRepository.findByAssetId(request.getAssetId()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new TicketValidationException("Asset ID already exists");
            }
        });
        asset.setAssetId(request.getAssetId().trim());
        applyRequestFields(asset, request);
        asset.setUpdatedAt(Instant.now());
        Asset saved = assetRepository.save(asset);
        audit("ASSET_UPDATED", saved.getId(), null, saved.getAssetId(), performedByUsername);
        return saved;
    }

    public Asset changeStatus(String id, AssetStatus newStatus, String performedByUsername) {
        Asset asset = get(id);
        AssetStatus previous = asset.getCurrentStatus();
        asset.setCurrentStatus(newStatus);
        asset.setUpdatedAt(Instant.now());
        Asset saved = assetRepository.save(asset);
        audit("ASSET_STATUS_CHANGED", saved.getId(), previous == null ? null : previous.name(), newStatus.name(),
                performedByUsername);
        return saved;
    }

    private void applyRequestFields(Asset asset, AssetRequest request) {
        if (StringUtils.hasText(request.getAssetTypeId())) {
            AssetType assetType = assetTypeRepository.findById(request.getAssetTypeId())
                    .orElseThrow(() -> new TicketValidationException("Invalid asset type"));
            asset.setAssetTypeId(assetType.getId());
            asset.setAssetTypeName(assetType.getName());
        } else {
            asset.setAssetTypeId(null);
            asset.setAssetTypeName(null);
        }

        asset.setSerialNumber(request.getSerialNumber());
        asset.setModel(request.getModel());
        asset.setManufacturer(request.getManufacturer());
        asset.setLocation(request.getLocation());
        asset.setPurchaseDate(request.getPurchaseDate());
        asset.setWarrantyExpiryDate(request.getWarrantyExpiryDate());
        asset.setWarrantyProvider(request.getWarrantyProvider());
        asset.setCurrentStatus(request.getCurrentStatus());

        if (StringUtils.hasText(request.getDepartmentId())) {
            Department department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new TicketValidationException("Invalid department"));
            asset.setDepartmentId(department.getId());
            asset.setDepartmentName(department.getDepartmentName());
        } else {
            asset.setDepartmentId(null);
            asset.setDepartmentName(null);
        }

        if (StringUtils.hasText(request.getAssignedUserId())) {
            User user = userRepository.findById(request.getAssignedUserId())
                    .orElseThrow(() -> new TicketValidationException("Invalid assigned user"));
            asset.setAssignedUserId(user.getId());
            asset.setAssignedUserName(user.getName());
        } else {
            asset.setAssignedUserId(null);
            asset.setAssignedUserName(null);
        }
    }

    private void audit(String action, String entityId, String previousValue, String newValue, String performedByUsername) {
        User performer = userRepository.findByUsername(performedByUsername)
                .orElseThrow(() -> new TicketValidationException("Authenticated user could not be resolved"));
        auditLogService.record(action, "ASSET", entityId, previousValue, newValue, null, performer);
    }
}
