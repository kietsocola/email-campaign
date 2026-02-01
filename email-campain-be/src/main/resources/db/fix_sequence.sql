-- RUN THIS SCRIPT TO FIX DUPLICATE KEY ERROR
-- Execute this in PostgreSQL before restarting the application

-- Step 1: Create sequence if not exists
CREATE SEQUENCE IF NOT EXISTS shared_sequence
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

-- Step 2: Reset sequence to MAX(id) + 100 across all tables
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

-- Step 3: Verify
SELECT last_value FROM shared_sequence;
