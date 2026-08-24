package com.example.demo.repository;

import com.example.demo.model.SlaRule;
import com.example.demo.model.enums.TicketPriority;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface SlaRuleRepository extends MongoRepository<SlaRule, String> {

    Optional<SlaRule> findByPriority(TicketPriority priority);

    List<SlaRule> findByActiveTrue();
}
