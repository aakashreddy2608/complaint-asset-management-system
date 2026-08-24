package com.example.demo.repository;

import com.example.demo.model.Asset;
import com.example.demo.model.enums.AssetStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface AssetRepository extends MongoRepository<Asset, String> {

    Optional<Asset> findByAssetId(String assetId);

    List<Asset> findByDepartmentId(String departmentId);

    List<Asset> findByAssignedUserId(String assignedUserId);

    List<Asset> findByCurrentStatus(AssetStatus currentStatus);

    List<Asset> findByAssetTypeId(String assetTypeId);
}
