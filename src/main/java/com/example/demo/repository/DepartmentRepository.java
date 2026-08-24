package com.example.demo.repository;

import com.example.demo.model.Department;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends MongoRepository<Department, String> {

    Optional<Department> findByDepartmentCode(String departmentCode);

    List<Department> findByActiveTrue();
}
