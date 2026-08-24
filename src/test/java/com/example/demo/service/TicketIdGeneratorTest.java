package com.example.demo.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the ticket ID format (HD-YYYY-XXXXXX) and, most importantly, that repeated generation
 * never produces a duplicate - backed by MongoDB's atomic findAndModify $inc (see
 * TicketIdGenerator), not a read-then-increment race. Phase 10's manual 20-concurrent-request test
 * exercised the full HTTP/JSF path; this covers the generator itself at the unit level so
 * regressions are caught by `mvn test` without needing a running server.
 */
@SpringBootTest
class TicketIdGeneratorTest {

    private static final Pattern TICKET_ID_PATTERN = Pattern.compile("^HD-\\d{4}-\\d{6}$");

    @Autowired
    private TicketIdGenerator ticketIdGenerator;

    @Test
    void generatedIdsMatchExpectedFormat() {
        String ticketId = ticketIdGenerator.nextTicketId();
        assertThat(ticketId).matches(TICKET_ID_PATTERN.pattern());
    }

    @Test
    void repeatedGenerationNeverProducesDuplicates() {
        int count = 25;
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < count; i++) {
            String id = ticketIdGenerator.nextTicketId();
            assertThat(id).isNotNull().matches(TICKET_ID_PATTERN.pattern());
            ids.add(id);
        }
        assertThat(ids).hasSize(count);
    }

    @Test
    void sequenceNumbersAreStrictlyIncreasing() {
        String first = ticketIdGenerator.nextTicketId();
        String second = ticketIdGenerator.nextTicketId();

        int firstSeq = Integer.parseInt(first.substring(first.length() - 6));
        int secondSeq = Integer.parseInt(second.substring(second.length() - 6));

        assertThat(secondSeq).isEqualTo(firstSeq + 1);
    }
}
