package com.example.demo.repository;

import com.example.demo.model.User;
import com.example.demo.model.enums.Role;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    List<User> findByDepartmentId(String departmentId);

    List<User> findByRole(Role role);
}
