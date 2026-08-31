package com.resolveai.ticket;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketKeyGenerator {

    private final JdbcTemplate jdbcTemplate;

    public TicketKeyGenerator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public String nextKey() {
        Long value = jdbcTemplate.queryForObject(
                "UPDATE ticket_key_sequence SET next_value = next_value + 1 WHERE id = 1 RETURNING next_value",
                Long.class
        );
        return "RAI-" + value;
    }
}
