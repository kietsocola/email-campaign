package com.project.emailcampaign.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Initializes the shared_sequence to avoid duplicate key errors
 * when migrating from IDENTITY to SEQUENCE generation strategy.
 *
 * This runs once at application startup and ensures the sequence
 * starts from a value greater than any existing ID in the database.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SequenceInitializer {

    private final JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void initializeSequence() {
        try {
            // Find max ID across all tables that use the shared sequence
            Long maxId = jdbcTemplate.queryForObject("""
                SELECT GREATEST(
                    COALESCE((SELECT MAX(id) FROM recipients), 0),
                    COALESCE((SELECT MAX(id) FROM campaigns), 0),
                    COALESCE((SELECT MAX(id) FROM email_logs), 0),
                    COALESCE((SELECT MAX(id) FROM email_templates), 0),
                    COALESCE((SELECT MAX(id) FROM campaign_recipients), 0),
                    COALESCE((SELECT MAX(id) FROM users), 0)
                )
                """, Long.class);

            if (maxId == null) {
                maxId = 0L;
            }

            // Get current sequence value
            Long currentSeqValue = jdbcTemplate.queryForObject(
                "SELECT last_value FROM shared_sequence", Long.class);

            // Only update if sequence is behind
            if (currentSeqValue == null || currentSeqValue <= maxId) {
                long newValue = maxId + 100; // Add buffer
                jdbcTemplate.execute("ALTER SEQUENCE shared_sequence RESTART WITH " + newValue);
                log.info("Sequence 'shared_sequence' reset from {} to {} (max ID was {})",
                        currentSeqValue, newValue, maxId);
            } else {
                log.info("Sequence 'shared_sequence' is already at {} (max ID is {}), no reset needed",
                        currentSeqValue, maxId);
            }

        } catch (Exception e) {
            log.warn("Could not initialize sequence (may not exist yet): {}", e.getMessage());
            // This is expected on first run before Hibernate creates the sequence
        }
    }
}
