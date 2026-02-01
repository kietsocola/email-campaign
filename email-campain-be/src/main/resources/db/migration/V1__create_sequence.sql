-- Create shared sequence for batch insert optimization
-- This sequence is used by all entities extending BaseEntity
-- allocationSize = 50 means Hibernate pre-allocates 50 IDs at a time

CREATE SEQUENCE IF NOT EXISTS shared_sequence
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

-- IMPORTANT: If migrating from IDENTITY to SEQUENCE, run this to reset sequence
-- to avoid duplicate key errors. This sets sequence to MAX(id) + 50 across all tables.
DO $$
DECLARE
    max_id BIGINT;
BEGIN
    SELECT GREATEST(
        COALESCE((SELECT MAX(id) FROM recipients), 0),
        COALESCE((SELECT MAX(id) FROM campaigns), 0),
        COALESCE((SELECT MAX(id) FROM email_logs), 0),
        COALESCE((SELECT MAX(id) FROM email_templates), 0),
        COALESCE((SELECT MAX(id) FROM campaign_recipients), 0),
        COALESCE((SELECT MAX(id) FROM users), 0)
    ) + 100 INTO max_id;

    EXECUTE 'ALTER SEQUENCE shared_sequence RESTART WITH ' || max_id;
    RAISE NOTICE 'Sequence reset to: %', max_id;
END $$;

-- Add indexes for performance optimization
CREATE INDEX IF NOT EXISTS idx_recipient_email ON recipient(email);
CREATE INDEX IF NOT EXISTS idx_email_log_campaign_status ON email_log(campaign_id, status);
CREATE INDEX IF NOT EXISTS idx_email_log_status ON email_log(status);
CREATE INDEX IF NOT EXISTS idx_email_log_created_at ON email_log(created_at);
CREATE INDEX IF NOT EXISTS idx_campaign_recipient_campaign ON campaign_recipient(campaign_id);
