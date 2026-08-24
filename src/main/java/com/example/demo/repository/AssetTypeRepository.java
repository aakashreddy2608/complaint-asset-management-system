package com.example.demo.repository;

import com.example.demo.model.AssetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface AssetTypeRepository extends MongoRepository<AssetType, String> {

    Optional<AssetType> findByCode(String code);

    List<AssetType> findByActiveTrue();

    Page<AssetType> findAllByOrderByNameAsc(Pageable pageable);
}
