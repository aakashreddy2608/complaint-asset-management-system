package com.example.demo.repository;

import com.example.demo.model.Location;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface LocationRepository extends MongoRepository<Location, String> {

    Optional<Location> findByCode(String code);

    List<Location> findByActiveTrue();

    Page<Location> findAllByOrderByNameAsc(Pageable pageable);
}
