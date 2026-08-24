package com.example.demo.service;

import com.example.demo.exception.TicketIdGenerationException;
import org.bson.Document;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.time.Year;

/**
 * Generates HD-YYYY-XXXXXX ticket IDs from a per-year counter document in the "counters"
 * collection (e.g. {"_id": "ticket_2026", "sequence": 451}). Uses MongoDB's atomic
 * findAndModify with $inc — a single-document operation the server serializes internally —
 * so concurrent callers can never receive the same sequence number, without needing
 * multi-document transactions (which a standalone mongod does not support).
 */
@Component
public class TicketIdGenerator {

    private static final int MAX_SEQUENCE = 999_999;
    private static final String COUNTERS_COLLECTION = "counters";
    private static final String COUNTER_PREFIX = "ticket_";

    private final MongoTemplate mongoTemplate;

    public TicketIdGenerator(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public String nextTicketId() {
        int year = Year.now().getValue();
        String counterId = COUNTER_PREFIX + year;

        Query query = Query.query(Criteria.where("_id").is(counterId));
        Update update = new Update().inc("sequence", 1);
        FindAndModifyOptions options = FindAndModifyOptions.options().returnNew(true).upsert(true);

        Document counter = mongoTemplate.findAndModify(query, update, options, Document.class, COUNTERS_COLLECTION);
        if (counter == null) {
            throw new TicketIdGenerationException("Failed to generate a ticket sequence for year " + year);
        }

        long sequence = ((Number) counter.get("sequence")).longValue();
        if (sequence > MAX_SEQUENCE) {
            throw new TicketIdGenerationException("Ticket ID sequence exhausted for year " + year);
        }

        return String.format("HD-%d-%06d", year, sequence);
    }
}
