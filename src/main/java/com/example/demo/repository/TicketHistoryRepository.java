package com.example.demo.repository;

import com.example.demo.model.TicketHistory;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface TicketHistoryRepository extends MongoRepository<TicketHistory, String> {

    List<TicketHistory> findByTicketIdOrderByTimestampAsc(String ticketId);
}
